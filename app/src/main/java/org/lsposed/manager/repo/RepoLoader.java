/*
 * This file is part of LSPosed.
 *
 * LSPosed is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * LSPosed is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LSPosed.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Copyright (C) 2020 EdXposed Contributors
 * Copyright (C) 2021 LSPosed Contributors
 */

package org.lsposed.manager.repo;

import android.content.res.Resources;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;

import org.lsposed.manager.App;
import org.lsposed.manager.R;
import org.lsposed.manager.repo.model.OnlineModule;
import org.lsposed.manager.repo.model.Release;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;

import okhttp3.CacheControl;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class RepoLoader {
    private static RepoLoader instance = null;
    private volatile Map<String, OnlineModule> onlineModules = new ConcurrentHashMap<>();
    private volatile Map<String, ModuleVersion> latestVersion = new ConcurrentHashMap<>();

    public static class ModuleVersion {
        public String versionName;
        public long versionCode;

        private ModuleVersion(long versionCode, String versionName) {
            this.versionName = versionName;
            this.versionCode = versionCode;
        }

        public boolean upgradable(long versionCode, String versionName) {
            return this.versionCode > versionCode || (this.versionCode == versionCode && !versionName.replace(' ', '_').equals(this.versionName));
        }

    }

    private final Path repoFile = Paths.get(App.getInstance().getFilesDir().getAbsolutePath(), "repo.json");
    private final Set<RepoListener> listeners = ConcurrentHashMap.newKeySet();
    // Once the initial load completes, keep serving the last published data
    // throughout refreshes. Hiding it while a request is in flight makes a
    // newly opened page empty and can make an in-flight filter treat every
    // module as having no releases. The adapter tracks its refresh spinner.
    private volatile boolean repoLoaded = false;
    private volatile String requestedUpdateChannel;
    private static final String MIRROR_REPO_URL = "https://backup.modules.lsposed.org/";
    private static final String SITE_REPO_URL = "https://modules.lsposed.org/";
    private static final int MODULE_LIST_READ_AHEAD = 4;
    private static final int MODULE_LIST_FULL_WALK_BATCH = 8;
    private static final int MODULE_LIST_MAX_PAGES = 200;
    private static final CacheControl NO_CACHE = new CacheControl.Builder().noCache().build();
    // backup.modules.lsposed.org serves the full modules.json snapshot, but rebuilds
    // periodically and can lag days behind. modules.lsposed.org returns 403 for
    // modules.json, yet serves live newest-first pages at module-list/<n>.json.
    // We load the mirror snapshot as base and overlay live pages until a page agrees.
    private static final String[] listRepoUrls = new String[]{
            MIRROR_REPO_URL
    };
    // Per-module detail JSON is live on modules.lsposed.org and lags on the mirror,
    // so query the live site first and keep the mirror as fallback.
    private static final String[] detailRepoUrls = new String[]{
            SITE_REPO_URL,
            MIRROR_REPO_URL
    };
    // Each module is mirrored as a GitHub repo under this org; used as a
    // last-resort README source when the JSON API omits it or is unreachable.
    private static final String moduleGithubReadmeUrl = "https://api.github.com/repos/Xposed-Modules-Repo/%s/readme";
    private final Resources resources = App.getInstance().getResources();
    private final String[] channels = resources.getStringArray(R.array.update_channel_values);

    static class ModuleListPage {
        List<OnlineModule> modules;
        int page;
        int pageCount;
        int total;
    }

    public boolean isRepoLoaded() {
        return repoLoaded;
    }

    public static synchronized RepoLoader getInstance() {
        if (instance == null) {
            instance = new RepoLoader();
            App.getExecutorService().submit(() -> instance.loadLocalData(true));
        }
        return instance;
    }

    synchronized public void loadRemoteData() {
        boolean loaded = false;
        Throwable lastError = null;
        try {
            Map<String, OnlineModule> merged = new LinkedHashMap<>();
            boolean hasBase = false;
            String baseRawJson = null;
            for (String candidateRepoUrl : listRepoUrls) {
                try {
                    String bodyString = requestString(candidateRepoUrl + "modules.json");
                    OnlineModule[] repoModules = parseRepoModules(bodyString);
                    for (OnlineModule module : repoModules) {
                        if (module != null && module.getName() != null && !module.getName().isEmpty()) {
                            merged.put(module.getName(), module);
                        }
                    }
                    hasBase = !merged.isEmpty();
                    baseRawJson = bodyString;
                    Log.i(App.TAG, "repo: fetched base module list from " + candidateRepoUrl + " (" + merged.size() + " entries, " + bodyString.length() + " bytes)");
                    break;
                } catch (Throwable t) {
                    lastError = t;
                    Log.e(App.TAG, "load remote data from " + candidateRepoUrl, t);
                }
            }

            int siteUpdatedCount = 0;
            boolean siteComplete = false;
            try {
                int[] stats = overlayLiveModuleList(merged, hasBase);
                siteUpdatedCount = stats[0];
                siteComplete = stats[1] != 0;
            } catch (Throwable t) {
                lastError = t;
                Log.w(App.TAG, "repo: live module-list overlay failed", t);
            }

            if (hasBase || (siteComplete && !merged.isEmpty())) {
                OnlineModule[] repoModules = merged.values().toArray(OnlineModule[]::new);
                String serialized = (siteUpdatedCount == 0 && baseRawJson != null)
                        ? baseRawJson
                        : new Gson().toJson(repoModules);
                Files.write(repoFile, serialized.getBytes(StandardCharsets.UTF_8));
                Log.i(App.TAG, "repo: published " + repoModules.length + " modules (hasBase=" + hasBase + ", siteUpdated=" + siteUpdatedCount + ", siteComplete=" + siteComplete + ")");
                replaceRepoModules(repoModules);
                loaded = true;
            } else if (lastError != null) {
                for (RepoListener listener : listeners) {
                    listener.onThrowable(lastError);
                }
            }
        } catch (Throwable t) {
            lastError = t;
            Log.e(App.TAG, "load remote data failed", t);
            for (RepoListener listener : listeners) {
                listener.onThrowable(t);
            }
        } finally {
            if (!loaded) {
                Log.w(App.TAG, "repo: module list load failed on all mirrors, keeping cached data (" + onlineModules.size() + " modules)");
                repoLoaded = true;
                for (RepoListener listener : listeners) {
                    listener.onRepoLoaded();
                }
            }
        }
    }

    /**
     * Walks {@code modules.lsposed.org/module-list/<n>.json} newest-first and merges
     * entries that are newer than (or absent from) the mirror snapshot. Stops at the
     * first page that fully agrees with the mirror.
     *
     * @return {@code [updatedEntryCount, completedFlag (1 or 0)]}
     */
    private int[] overlayLiveModuleList(Map<String, OnlineModule> merged, boolean hasBase) throws IOException {
        ModuleListPage firstPage = fetchModuleListPage(1);
        int pageCount = Math.max(1, Math.min(firstPage.pageCount, MODULE_LIST_MAX_PAGES));
        int totalUpdated = mergePageEntries(merged, firstPage);
        int pagesRead = 1;
        if (pageCount == 1 || (hasBase && totalUpdated == 0)) {
            Log.i(App.TAG, "repo: live site read 1/" + pageCount + " pages, updated " + totalUpdated + " entries");
            return new int[]{totalUpdated, 1};
        }

        int batchSize = hasBase ? MODULE_LIST_READ_AHEAD : MODULE_LIST_FULL_WALK_BATCH;
        int nextPage = 2;
        while (nextPage <= pageCount) {
            int endPage = Math.min(pageCount, nextPage + batchSize - 1);
            List<Future<ModuleListPage>> futures = new ArrayList<>(endPage - nextPage + 1);
            for (int p = nextPage; p <= endPage; p++) {
                final int pageNum = p;
                futures.add(App.getExecutorService().submit(() -> fetchModuleListPage(pageNum)));
            }
            for (int i = 0; i < futures.size(); i++) {
                ModuleListPage page;
                try {
                    page = futures.get(i).get();
                } catch (Throwable t) {
                    cancelRemaining(futures, i + 1);
                    if (hasBase) {
                        Log.w(App.TAG, "repo: live site walk stopped at page " + (nextPage + i) + ": " + t.getMessage());
                        return new int[]{totalUpdated, 0};
                    }
                    throw new IOException("Failed to fetch module-list page " + (nextPage + i), t);
                }
                pagesRead = nextPage + i;
                int updatedOnPage = mergePageEntries(merged, page);
                totalUpdated += updatedOnPage;
                if (hasBase && updatedOnPage == 0) {
                    cancelRemaining(futures, i + 1);
                    Log.i(App.TAG, "repo: live site read " + pagesRead + "/" + pageCount + " pages (converged), updated " + totalUpdated + " entries");
                    return new int[]{totalUpdated, 1};
                }
            }
            nextPage = endPage + 1;
        }
        Log.i(App.TAG, "repo: live site read all " + pagesRead + "/" + pageCount + " pages, updated " + totalUpdated + " entries");
        return new int[]{totalUpdated, 1};
    }

    private static void cancelRemaining(List<Future<ModuleListPage>> futures, int startIndex) {
        for (int j = startIndex; j < futures.size(); j++) {
            futures.get(j).cancel(true);
        }
    }

    private ModuleListPage fetchModuleListPage(int pageNumber) throws IOException {
        String bodyString = requestString(SITE_REPO_URL + "module-list/" + pageNumber + ".json");
        ModuleListPage page = new Gson().fromJson(bodyString, ModuleListPage.class);
        if (page == null || page.modules == null) {
            throw new IOException("Invalid module-list page " + pageNumber);
        }
        return page;
    }

    static int mergePageEntries(Map<String, OnlineModule> modules, ModuleListPage page) {
        if (page == null || page.modules == null) return 0;
        int updated = 0;
        for (OnlineModule entry : page.modules) {
            if (mergePageEntry(modules, entry)) {
                updated++;
            }
        }
        return updated;
    }

    /**
     * Folds a single live module-list page entry into {@code modules}.
     * Compares only release versions/timestamps (not prose fields whose wording
     * differs between hosts) so pagination converges on the first matching page.
     */
    static boolean mergePageEntry(Map<String, OnlineModule> modules, @Nullable OnlineModule entry) {
        if (entry == null || entry.getName() == null || entry.getName().isEmpty()) {
            return false;
        }
        OnlineModule known = modules.get(entry.getName());
        if (known == null) {
            if (entry.isHide() == null) entry.setHide(false);
            if (entry.getReleases() == null) entry.setReleases(new ArrayList<>());
            if (entry.getBetaReleases() == null) entry.setBetaReleases(new ArrayList<>());
            if (entry.getSnapshotReleases() == null) entry.setSnapshotReleases(new ArrayList<>());
            entry.releasesLoaded = false;
            modules.put(entry.getName(), entry);
            return true;
        }

        String entryRelease = safeString(entry.getLatestRelease());
        String entryReleaseTime = safeString(entry.getLatestReleaseTime());
        String entryBetaTime = safeString(entry.getLatestBetaReleaseTime());
        String entrySnapshotTime = safeString(entry.getLatestSnapshotReleaseTime());

        boolean newerRelease = !entryRelease.isEmpty()
                && !entryRelease.equals(safeString(known.getLatestRelease()))
                && entryReleaseTime.compareTo(safeString(known.getLatestReleaseTime())) >= 0;
        boolean newerBeta = entryBetaTime.compareTo(safeString(known.getLatestBetaReleaseTime())) > 0;
        boolean newerSnapshot = entrySnapshotTime.compareTo(safeString(known.getLatestSnapshotReleaseTime())) > 0;
        if (!newerRelease && !newerBeta && !newerSnapshot) {
            return false;
        }

        if (entry.getDescription() != null) known.setDescription(entry.getDescription());
        if (entry.getSummary() != null) known.setSummary(entry.getSummary());
        if (entry.getUrl() != null) known.setUrl(entry.getUrl());
        if (entry.getHomepageUrl() != null) known.setHomepageUrl(entry.getHomepageUrl());
        if (entry.getSourceUrl() != null) known.setSourceUrl(entry.getSourceUrl());
        if (entry.getStargazerCount() != null) known.setStargazerCount(entry.getStargazerCount());
        if (entry.getUpdatedAt() != null) known.setUpdatedAt(entry.getUpdatedAt());
        if (newerRelease) {
            known.setLatestRelease(entry.getLatestRelease());
            known.setLatestReleaseTime(entry.getLatestReleaseTime());
        }
        if (newerBeta) {
            known.setLatestBetaRelease(entry.getLatestBetaRelease());
            known.setLatestBetaReleaseTime(entry.getLatestBetaReleaseTime());
        }
        if (newerSnapshot) {
            known.setLatestSnapshotRelease(entry.getLatestSnapshotRelease());
            known.setLatestSnapshotReleaseTime(entry.getLatestSnapshotReleaseTime());
        }
        // Clear outdated snapshot releases so the detail view fetches fresh APKs from the live site.
        known.setReleases(new ArrayList<>());
        known.setBetaReleases(new ArrayList<>());
        known.setSnapshotReleases(new ArrayList<>());
        known.releasesLoaded = false;
        return true;
    }

    private static String safeString(@Nullable String s) {
        return s == null ? "" : s;
    }

    private OnlineModule[] parseRepoModules(String bodyString) throws IOException {
        Gson gson = new Gson();
        OnlineModule[] repoModules = gson.fromJson(bodyString, OnlineModule[].class);
        if (repoModules == null) {
            throw new IOException("Invalid repo response");
        }
        return repoModules;
    }

    private void replaceRepoModules(OnlineModule[] repoModules) {
        Map<String, OnlineModule> modules = new ConcurrentHashMap<>();
        Arrays.stream(repoModules).forEach(onlineModule -> modules.put(onlineModule.getName(), onlineModule));
        var channel = App.getPreferences().getString("update_channel", channels[0]);
        onlineModules = modules;
        Log.i(App.TAG, "repo: onlineModules replaced, now " + modules.size() + " modules (channel=" + channel + ")");
        updateLatestVersion(repoModules, channel);
    }

    private String requestString(String url) throws IOException {
        try (var response = App.getOkHttpClient().newCall(new Request.Builder().url(url).cacheControl(NO_CACHE).build()).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Unexpected response " + response.code() + " from " + response.request().url());
            }
            ResponseBody body = response.body();
            if (body == null) {
                throw new IOException("Empty response from " + response.request().url());
            }
            String bodyString = body.string();
            if (bodyString.trim().isEmpty()) {
                throw new IOException("Empty response from " + response.request().url());
            }
            return bodyString;
        }
    }

    synchronized public void loadLocalData(boolean updateRemoteRepo) {
        Log.i(App.TAG, "repo: loadLocalData(updateRemoteRepo=" + updateRemoteRepo + "), cacheExists=" + Files.exists(repoFile));
        try {
            if (Files.notExists(repoFile)) {
                loadRemoteData();
                updateRemoteRepo = false;
            }
            byte[] encoded = Files.readAllBytes(repoFile);
            String bodyString = new String(encoded, StandardCharsets.UTF_8);
            OnlineModule[] repoModules = parseRepoModules(bodyString);
            Log.i(App.TAG, "repo: loadLocalData parsed " + repoModules.length + " modules from cache (" + encoded.length + " bytes)");
            replaceRepoModules(repoModules);
        } catch (Throwable t) {
            Log.e(App.TAG, "repo: loadLocalData failed", t);
            for (RepoListener listener : listeners) {
                listener.onThrowable(t);
            }
        } finally {
            repoLoaded = true;
            for (RepoListener listener : listeners) {
                listener.onRepoLoaded();
            }
            if (updateRemoteRepo) loadRemoteData();
        }
    }

    @Nullable
    static ModuleVersion resolveModuleVersion(OnlineModule module, String channel, String[] channels) {
        String release = module.getLatestRelease();
        if (channel.equals(channels[1]) && module.getLatestBetaRelease() != null && !module.getLatestBetaRelease().isEmpty()) {
            release = module.getLatestBetaRelease();
        } else if (channel.equals(channels[2])) {
            if (module.getLatestSnapshotRelease() != null && !module.getLatestSnapshotRelease().isEmpty())
                release = module.getLatestSnapshotRelease();
            else if (module.getLatestBetaRelease() != null && !module.getLatestBetaRelease().isEmpty())
                release = module.getLatestBetaRelease();
        }
        if (release == null || release.isEmpty()) return null;
        var splits = release.split("-", 2);
        if (splits.length < 2) return null;
        try {
            return new ModuleVersion(Long.parseLong(splits[0]), splits[1]);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    synchronized private void updateLatestVersion(OnlineModule[] onlineModules, String channel) {
        Map<String, ModuleVersion> versions = new ConcurrentHashMap<>();
        for (var module : onlineModules) {
            ModuleVersion ver = resolveModuleVersion(module, channel, channels);
            if (ver == null) continue;
            String pkgName = module.getName();
            if (pkgName != null) {
                versions.put(pkgName, ver);
            }
        }
        latestVersion = versions;
        repoLoaded = true;
        for (RepoListener listener : listeners) {
            listener.onRepoLoaded();
        }
    }

    private void updateSingleModuleLatestVersion(String packageName, OnlineModule module) {
        var channel = App.getPreferences().getString("update_channel", channels[0]);
        ModuleVersion ver = resolveModuleVersion(module, channel, channels);
        if (ver != null) {
            latestVersion.put(packageName, ver);
        }
    }

    public void updateLatestVersion(String channel) {
        requestedUpdateChannel = channel;
        // Settings calls this on the main thread. A remote refresh holds the
        // writer lock during network I/O, so wait and read its result on a
        // worker, discarding an older channel selection if another followed.
        App.getExecutorService().submit(() -> {
            synchronized (this) {
                if (repoLoaded && channel.equals(requestedUpdateChannel)) {
                    updateLatestVersion(onlineModules.values().toArray(OnlineModule[]::new), channel);
                }
            }
        });
    }

    @Nullable
    public ModuleVersion getModuleLatestVersion(String packageName) {
        return repoLoaded ? latestVersion.getOrDefault(packageName, null) : null;
    }

    public boolean hasRelease(@Nullable OnlineModule module) {
        if (module == null) return false;
        var releases = getReleases(module.getName());
        if (releases != null && !releases.isEmpty()) return true;
        return !safeString(module.getLatestRelease()).isEmpty()
                || !safeString(module.getLatestBetaRelease()).isEmpty()
                || !safeString(module.getLatestSnapshotRelease()).isEmpty()
                || !safeString(module.getLatestBetaReleaseTime()).isEmpty()
                || !safeString(module.getLatestSnapshotReleaseTime()).isEmpty();
    }

    @Nullable
    public List<Release> getReleases(String packageName) {
        var channel = App.getPreferences().getString("update_channel", channels[0]);
        List<Release> releases = new ArrayList<>();
        if (repoLoaded) {
            var module = onlineModules.get(packageName);
            if (module != null) {
                releases = module.getReleases();
                if (!module.releasesLoaded) {
                    if (channel.equals(channels[1]) && !(module.getBetaReleases() != null && module.getBetaReleases().isEmpty())) {
                        releases = module.getBetaReleases();
                    } else if (channel.equals(channels[2]))
                        if (!(module.getSnapshotReleases() != null && module.getSnapshotReleases().isEmpty()))
                            releases = module.getSnapshotReleases();
                        else if (!(module.getBetaReleases() != null && module.getBetaReleases().isEmpty()))
                            releases = module.getBetaReleases();
                }
            }
        }
        return releases;
    }

    @Nullable
    public String getLatestReleaseTime(String packageName, String channel) {
        String releaseTime = null;
        if (repoLoaded) {
            var module = onlineModules.get(packageName);
            if (module != null) {
                releaseTime = module.getLatestReleaseTime();
                if (channel.equals(channels[1]) && module.getLatestBetaReleaseTime() != null) {
                    releaseTime = module.getLatestBetaReleaseTime();
                } else if (channel.equals(channels[2]))
                    if (module.getLatestSnapshotReleaseTime() != null)
                        releaseTime = module.getLatestSnapshotReleaseTime();
                    else if (module.getLatestBetaReleaseTime() != null)
                        releaseTime = module.getLatestBetaReleaseTime();
            }
        }
        return releaseTime;
    }

    public void loadRemoteReleases(String packageName) {
        loadRemoteReleases(packageName, 0);
    }

    private void loadRemoteReleases(String packageName, int attempt) {
        if (attempt >= detailRepoUrls.length) {
            // Every detail mirror failed; fall back to the module's GitHub repo
            // so we can at least recover the README instead of failing outright.
            Log.w(App.TAG, "repo: detail mirrors exhausted for " + packageName + ", falling back to GitHub README");
            loadReadmeFromGithub(packageName, null, new IOException("All module detail mirrors failed for " + packageName));
            return;
        }
        String candidateRepoUrl = detailRepoUrls[attempt];
        Log.i(App.TAG, "repo: loadRemoteReleases " + packageName + " attempt " + attempt + " -> " + candidateRepoUrl);
        App.getOkHttpClient().newCall(new Request.Builder()
                .url(String.format(candidateRepoUrl + "module/%s.json", packageName))
                .cacheControl(NO_CACHE)
                .build()).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.w(App.TAG, "repo: detail fetch failed for " + packageName + " from " + call.request().url() + ": " + e.getMessage());
                loadRemoteReleases(packageName, attempt + 1);
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                if (!response.isSuccessful()) {
                    Log.w(App.TAG, "repo: detail unexpected response " + response.code() + " for " + packageName + " from " + call.request().url());
                    response.close();
                    loadRemoteReleases(packageName, attempt + 1);
                    return;
                }
                OnlineModule module;
                try (response) {
                    ResponseBody body = response.body();
                    if (body == null) {
                        throw new IOException("Empty response from " + call.request().url());
                    }
                    String bodyString = body.string();
                    if (bodyString.trim().isEmpty()) {
                        throw new IOException("Empty response from " + call.request().url());
                    }
                    Gson gson = new Gson();
                    module = gson.fromJson(bodyString, OnlineModule.class);
                    if (module == null) {
                        throw new IOException("Invalid response from " + call.request().url());
                    }
                    module.releasesLoaded = true;
                    onlineModules.replace(packageName, module);
                    updateSingleModuleLatestVersion(packageName, module);
                } catch (Throwable t) {
                    Log.e(App.TAG, "repo: detail parse failed for " + packageName, t);
                    loadRemoteReleases(packageName, attempt + 1);
                    return;
                }
                int releaseCount = module.getReleases() == null ? 0 : module.getReleases().size();
                Log.i(App.TAG, "repo: detail loaded for " + packageName + " from " + candidateRepoUrl + ", hasReadme=" + hasReadme(module) + ", releases=" + releaseCount);
                if (hasReadme(module)) {
                    for (RepoListener listener : listeners) {
                        listener.onModuleReleasesLoaded(module);
                    }
                } else {
                    // Detail loaded but carries no README; enrich it from GitHub
                    // before publishing so the README tab is not shown as empty.
                    Log.i(App.TAG, "repo: " + packageName + " detail has no README, fetching from GitHub");
                    loadReadmeFromGithub(packageName, module, null);
                }
            }
        });
    }

    private boolean hasReadme(@Nullable OnlineModule module) {
        return module != null && ((module.getReadmeHTML() != null && !module.getReadmeHTML().isEmpty())
                || (module.getReadme() != null && !module.getReadme().isEmpty()));
    }

    // Fetches the module's rendered README from its GitHub repo. When `loaded`
    // is non-null the detail JSON already succeeded (valid releases, README is a
    // bonus) and is always published; when null, the JSON mirrors were
    // unreachable, so we enrich the cached summary and surface `error` only if
    // even the GitHub fetch fails.
    private void loadReadmeFromGithub(String packageName, @Nullable OnlineModule loaded, @Nullable Throwable error) {
        OnlineModule target = loaded != null ? loaded : onlineModules.get(packageName);
        if (target == null) {
            Log.w(App.TAG, "repo: no cached module to enrich for " + packageName + ", giving up");
            if (error != null) {
                for (RepoListener listener : listeners) {
                    listener.onThrowable(error);
                }
            }
            return;
        }
        App.getOkHttpClient().newCall(new Request.Builder()
                .url(String.format(moduleGithubReadmeUrl, packageName))
                .header("Accept", "application/vnd.github.html+json")
                .build()).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                Log.w(App.TAG, "repo: GitHub README fetch failed for " + packageName + ": " + e.getMessage());
                publishReadmeFallback(packageName, target, null, loaded != null, error);
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                String html = null;
                try (response) {
                    if (response.isSuccessful()) {
                        ResponseBody body = response.body();
                        if (body != null) {
                            String bodyString = body.string();
                            if (!bodyString.trim().isEmpty()) {
                                html = bodyString;
                            }
                        }
                    } else {
                        Log.w(App.TAG, "repo: GitHub README unexpected response " + response.code() + " for " + packageName);
                    }
                } catch (Throwable t) {
                    Log.e(App.TAG, "repo: GitHub README read failed for " + packageName, t);
                }
                Log.i(App.TAG, "repo: GitHub README for " + packageName + " -> " + (html != null ? "recovered (" + html.length() + " bytes)" : "unavailable"));
                publishReadmeFallback(packageName, target, html, loaded != null, error);
            }
        });
    }

    private void publishReadmeFallback(String packageName, OnlineModule module, @Nullable String readmeHTML, boolean detailLoaded, @Nullable Throwable error) {
        if (readmeHTML != null) {
            module.setReadmeHTML(readmeHTML);
            onlineModules.replace(packageName, module);
        }
        if (detailLoaded || readmeHTML != null) {
            // The releases are already valid, or we recovered a README: publish
            // the (possibly enriched) module to the UI.
            Log.i(App.TAG, "repo: publishing " + packageName + " (detailLoaded=" + detailLoaded + ", readmeRecovered=" + (readmeHTML != null) + ")");
            for (RepoListener listener : listeners) {
                listener.onModuleReleasesLoaded(module);
            }
        } else if (error != null) {
            Log.w(App.TAG, "repo: nothing to publish for " + packageName + ", reporting failure");
            for (RepoListener listener : listeners) {
                listener.onThrowable(error);
            }
        }
    }

    public void addListener(RepoListener listener) {
        listeners.add(listener);
    }

    public void removeListener(RepoListener listener) {
        listeners.remove(listener);
    }

    @Nullable
    public OnlineModule getOnlineModule(String packageName) {
        return repoLoaded && packageName != null ? onlineModules.get(packageName) : null;
    }

    @Nullable
    public Collection<OnlineModule> getOnlineModules() {
        return repoLoaded ? onlineModules.values() : null;
    }

    public interface RepoListener {
        default void onRepoLoaded() {
        }

        default void onModuleReleasesLoaded(OnlineModule module) {
        }

        default void onThrowable(Throwable t) {
            Log.e(App.TAG, "load repo failed", t);
        }
    }
}
