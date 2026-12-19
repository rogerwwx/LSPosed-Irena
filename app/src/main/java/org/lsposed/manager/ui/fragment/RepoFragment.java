/*
 * <!--This file is part of LSPosed.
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
 * Copyright (C) 2021 LSPosed Contributors-->
 */

package org.lsposed.manager.ui.fragment;

import android.annotation.SuppressLint;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.TextView;
import android.text.format.DateUtils;
import android.util.TypedValue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.view.MenuProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.lsposed.manager.App;
import org.lsposed.manager.R;
import org.lsposed.manager.databinding.FragmentRepoBinding;
import org.lsposed.manager.databinding.ItemOnlinemoduleBinding;
import org.lsposed.manager.repo.RepoLoader;
import org.lsposed.manager.repo.model.OnlineModule;
import org.lsposed.manager.ui.widget.EmptyStateRecyclerView;
import org.lsposed.manager.ui.compose.ManagerNavigationController;
import org.lsposed.manager.util.ModuleUtil;
import org.lsposed.manager.util.SpanUtils;
import org.lsposed.manager.util.ThemeUtil;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import rikka.core.util.LabelComparator;
import rikka.core.util.ResourceUtils;
import rikka.recyclerview.RecyclerViewKt;

public class RepoFragment extends BaseFragment implements RepoLoader.RepoListener, ModuleUtil.ModuleListener, MenuProvider {
    protected FragmentRepoBinding binding;
    protected SearchView searchView;
    private SearchView.OnQueryTextListener mSearchListener;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private boolean preLoadWebview = true;

    private final RepoLoader repoLoader = RepoLoader.getInstance();
    private final ModuleUtil moduleUtil = ModuleUtil.getInstance();
    private RepoAdapter adapter;
    private final RecyclerView.AdapterDataObserver observer = new RecyclerView.AdapterDataObserver() {
        @Override
        public void onChanged() {
            binding.swipeRefreshLayout.setRefreshing(!adapter.isLoaded());
        }
    };

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        mSearchListener = new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                adapter.getFilter().filter(query);
                return false;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                adapter.getFilter().filter(newText);
                return false;
            }
        };
        super.onCreate(savedInstanceState);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentRepoBinding.inflate(getLayoutInflater(), container, false);
        binding.appBar.setLiftable(true);
        binding.recyclerView.getBorderViewDelegate().setBorderVisibilityChangedListener((top, oldTop, bottom, oldBottom) -> binding.appBar.setLifted(!top));
        setupToolbar(binding.toolbar, binding.clickView, R.string.module_repo, R.menu.menu_repo);
        binding.toolbar.setNavigationIcon(null);
        // Search lives on the toolbar as an expanding icon in both skins.
        searchView = setupToolbarSearch(binding.toolbar, mSearchListener);
        adapter = new RepoAdapter();
        adapter.setHasStableIds(true);
        adapter.registerAdapterDataObserver(observer);
        binding.recyclerView.setAdapter(adapter);
        binding.recyclerView.setHasFixedSize(true);
        binding.recyclerView.setLayoutManager(new LinearLayoutManager(requireActivity()));
        RecyclerViewKt.fixEdgeEffect(binding.recyclerView, false, true);
        ManagerNavigationController.applyFloatingBottomBarContentPadding(binding.recyclerView);
        binding.swipeRefreshLayout.setOnRefreshListener(adapter::fullRefresh);
        binding.swipeRefreshLayout.setProgressViewEndTarget(true, binding.swipeRefreshLayout.getProgressViewEndOffset());
        View.OnClickListener l = v -> {
            binding.recyclerView.smoothScrollToPosition(0);
            binding.appBar.setExpanded(true, true);
        };
        binding.toolbar.setOnClickListener(l);
        binding.clickView.setOnClickListener(l);
        repoLoader.addListener(this);
        moduleUtil.addListener(this);
        onRepoLoaded();
        return binding.getRoot();
    }

    private void updateRepoSummary() {
        final int[] count = new int[]{0};
        HashSet<String> processedModules = new HashSet<>();
        var modules = moduleUtil.getModules();
        if (modules != null && repoLoader.isRepoLoaded()) {
            modules.forEach((k, v) -> {
                        if (!processedModules.contains(k.first)) {
                            var ver = repoLoader.getModuleLatestVersion(k.first);
                            if (ver != null && ver.upgradable(v.versionCode, v.versionName)) {
                                ++count[0];
                            }
                            processedModules.add(k.first);
                        }
                    }
            );
        } else {
            count[0] = -1;
        }
        runOnUiThread(() -> {
            if (binding != null) {
                if (count[0] > 0) {
                    binding.toolbar.setSubtitle(getResources().getQuantityString(R.plurals.module_repo_upgradable, count[0], count[0]));
                } else if (count[0] == 0) {
                    binding.toolbar.setSubtitle(getResources().getString(R.string.module_repo_up_to_date));
                } else {
                    binding.toolbar.setSubtitle(getResources().getString(R.string.loading));
                }
                binding.toolbarLayout.setSubtitle(binding.toolbar.getSubtitle());
            }
        });
    }

    @Override
    public void onPrepareMenu(Menu menu) {
        int sort = App.getPreferences().getInt("repo_sort", 0);
        if (sort == 0) {
            menu.findItem(R.id.item_sort_by_name).setChecked(true);
        } else if (sort == 1) {
            menu.findItem(R.id.item_sort_by_update_time).setChecked(true);
        }
        menu.findItem(R.id.item_upgradable_first).setChecked(App.getPreferences().getBoolean("upgradable_first", true));
    }

    @Override
    public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        mHandler.removeCallbacksAndMessages(null);
        repoLoader.removeListener(this);
        moduleUtil.removeListener(this);
        adapter.unregisterAdapterDataObserver(observer);
        searchView = null;
        binding = null;
    }

    @Override
    public void onResume() {
        super.onResume();
        adapter.refresh();
        if (preLoadWebview) {
            mHandler.postDelayed(() -> new WebView(requireContext()), 500);
            preLoadWebview = false;
        }
    }

    @Override
    public void onRepoLoaded() {
        if (adapter != null) {
            adapter.refresh();
        }
        updateRepoSummary();
    }

    @Override
    public void onThrowable(Throwable t) {
        showHint(getString(R.string.repo_load_failed, t.getLocalizedMessage()), true);
        updateRepoSummary();
    }

    @Override
    public void onModulesReloaded() {
        updateRepoSummary();
    }

    @Override
    public boolean onMenuItemSelected(@NonNull MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.item_sort_by_name) {
            item.setChecked(true);
            App.getPreferences().edit().putInt("repo_sort", 0).apply();
            adapter.refresh();
        } else if (itemId == R.id.item_sort_by_update_time) {
            item.setChecked(true);
            App.getPreferences().edit().putInt("repo_sort", 1).apply();
            adapter.refresh();
        } else if (itemId == R.id.item_upgradable_first) {
            item.setChecked(!item.isChecked());
            App.getPreferences().edit().putBoolean("upgradable_first", item.isChecked()).apply();
            adapter.refresh();
        } else {
            return false;
        }
        return true;
    }

    private class RepoAdapter extends EmptyStateRecyclerView.EmptyStateAdapter<RepoAdapter.ViewHolder> implements Filterable {
        private List<OnlineModule> fullList, showList;
        private final FragmentRepoBinding viewBinding;
        private int refreshGeneration;
        private int filterGeneration;
        private final LabelComparator labelComparator = new LabelComparator();
        private boolean isLoaded = false;
        private final Resources resources = App.getInstance().getResources();
        private final String[] channels = resources.getStringArray(R.array.update_channel_values);
        private String channel;
        private final RepoLoader repoLoader = RepoLoader.getInstance();

        RepoAdapter() {
            viewBinding = binding;
            fullList = showList = Collections.emptyList();
        }

        private boolean isCurrentAdapter() {
            return binding == viewBinding && RepoFragment.this.adapter == this;
        }

        @NonNull
        @Override
        public RepoAdapter.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(ItemOnlinemoduleBinding.inflate(getLayoutInflater(), parent, false));
        }

        RepoLoader.ModuleVersion getUpgradableVer(OnlineModule module) {
            ModuleUtil.InstalledModule installedModule = moduleUtil.getModule(module.getName());
            if (installedModule != null) {
                var ver = repoLoader.getModuleLatestVersion(installedModule.packageName);
                if (ver != null && ver.upgradable(installedModule.versionCode, installedModule.versionName))
                    return ver;
            }
            return null;
        }

        private static Instant parseInstant(@Nullable String raw) {
            if (raw == null || raw.isEmpty()) return Instant.EPOCH;
            try {
                return Instant.parse(raw);
            } catch (Throwable ignored) {
                return Instant.EPOCH;
            }
        }

        @Override
        public void onBindViewHolder(@NonNull RepoAdapter.ViewHolder holder, int position) {
            OnlineModule module = showList.get(position);
            holder.appName.setText(module.getDescription());
            holder.appPackageName.setText(module.getName());
            Instant instant;
            channel = App.getPreferences().getString("update_channel", channels[0]);
            var latestReleaseTime = repoLoader.getLatestReleaseTime(module.getName(), channel);
            instant = parseInstant(latestReleaseTime != null ? latestReleaseTime : module.getLatestReleaseTime());
            var formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
                    .withLocale(App.getLocale()).withZone(ZoneId.systemDefault());
            if (ThemeUtil.isMiuixStyle()) {
                holder.publishedTime.setText(String.format(getString(R.string.module_repo_updated_time), formatter.format(instant)));
            } else {
                holder.relativeTime.setText(DateUtils.getRelativeTimeSpanString(
                        instant.toEpochMilli(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
            }
            SpannableStringBuilder sb = new SpannableStringBuilder();

            String summary = module.getSummary();
            if (summary != null) {
                sb.append(summary);
            }
            holder.appDescription.setVisibility(View.VISIBLE);
            holder.appDescription.setText(sb);
            sb = new SpannableStringBuilder();
            var upgradableVer = getUpgradableVer(module);
            if (upgradableVer != null) {
                String hint = getString(R.string.update_available, upgradableVer.versionName);
                SpanUtils.appendEmphasized(sb, hint, ResourceUtils.resolveColor(requireActivity().getTheme(), com.google.android.material.R.attr.colorPrimary));
            } else if (moduleUtil.getModule(module.getName()) != null) {
                String installed = getString(R.string.installed);
                sb.append(installed);
                final StyleSpan styleSpan = new StyleSpan(Typeface.ITALIC);
                sb.setSpan(styleSpan, sb.length() - installed.length(), sb.length(), Spannable.SPAN_INCLUSIVE_INCLUSIVE);
                final ForegroundColorSpan foregroundColorSpan = new ForegroundColorSpan(ResourceUtils.resolveColor(requireActivity().getTheme(), com.google.android.material.R.attr.colorSecondary));
                sb.setSpan(foregroundColorSpan, sb.length() - installed.length(), sb.length(), Spannable.SPAN_INCLUSIVE_INCLUSIVE);
            }
            if (sb.length() > 0) {
                holder.hint.setVisibility(View.VISIBLE);
                holder.hint.setText(sb);
            } else {
                holder.hint.setVisibility(View.GONE);
            }

            var stars = module.getStargazerCount();
            if (!ThemeUtil.isMiuixStyle() && stars != null && stars > 0) {
                holder.starGroup.setVisibility(View.VISIBLE);
                holder.starCount.setText(String.valueOf(stars));
            } else {
                holder.starGroup.setVisibility(View.GONE);
            }

            holder.itemView.setOnClickListener(v -> {
                searchView.clearFocus();
                Bundle args = new Bundle();
                args.putString("modulePackageName", module.getName());
                safeNavigate(R.id.repo_item_fragment, args);
            });
            holder.itemView.setTooltipText(module.getDescription());
        }

        @Override
        public int getItemCount() {
            return showList.size();
        }

        @SuppressLint("NotifyDataSetChanged")
        private void setLoaded(List<OnlineModule> list, boolean isLoaded) {
            if (list != null) showList = list;
            this.isLoaded = isLoaded;
            notifyDataSetChanged();
        }

        public void setData(Collection<OnlineModule> modules, int generation) {
            if (modules == null) return;
            String channel = App.getPreferences().getString("update_channel", channels[0]);
            int sort = App.getPreferences().getInt("repo_sort", 0);
            boolean upgradableFirst = App.getPreferences().getBoolean("upgradable_first", true);
            ConcurrentHashMap<String, Boolean> upgradable = new ConcurrentHashMap<>();
            List<OnlineModule> list = modules.parallelStream()
                    .filter(onlineModule -> !Boolean.TRUE.equals(onlineModule.isHide()) && repoLoader.hasRelease(onlineModule))
                    .sorted((a, b) -> {
                        if (upgradableFirst) {
                            var aUpgrade = upgradable.computeIfAbsent(a.getName(), n -> getUpgradableVer(a) != null);
                            var bUpgrade = upgradable.computeIfAbsent(b.getName(), n -> getUpgradableVer(b) != null);
                            if (aUpgrade && !bUpgrade) return -1;
                            else if (!aUpgrade && bUpgrade) return 1;
                        }
                        if (sort == 0) {
                            return labelComparator.compare(
                                    a.getDescription() != null ? a.getDescription() : "",
                                    b.getDescription() != null ? b.getDescription() : "");
                        } else {
                            return parseInstant(repoLoader.getLatestReleaseTime(b.getName(), channel))
                                    .compareTo(parseInstant(repoLoader.getLatestReleaseTime(a.getName(), channel)));
                        }
                    }).collect(Collectors.toList());
            runOnUiThread(() -> {
                if (!isCurrentAdapter() || generation != refreshGeneration) return;
                fullList = list;
                getFilter().filter(searchView != null ? searchView.getQuery().toString() : "");
            });
        }

        public void fullRefresh() {
            refresh(true);
        }

        public void refresh() {
            refresh(false);
        }

        private void refresh(boolean updateRemote) {
            runOnUiThread(() -> {
                if (!isCurrentAdapter()) return;
                // Register requests on the UI thread so a slower old worker
                // cannot replace a newer result or a recreated page's adapter.
                int generation = ++refreshGeneration;
                setLoaded(null, false);
                runAsync(() -> {
                    if (updateRemote) repoLoader.loadRemoteData();
                    setData(repoLoader.getOnlineModules(), generation);
                });
            });
        }

        @Override
        public long getItemId(int position) {
            return showList.get(position).getName().hashCode();
        }

        @Override
        public Filter getFilter() {
            return new ModuleFilter(fullList, refreshGeneration, ++filterGeneration);
        }

        @Override
        public boolean isLoaded() {
            return isLoaded && repoLoader.isRepoLoaded();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ConstraintLayout root;
            TextView appName;
            TextView appPackageName;
            TextView appDescription;
            TextView hint;
            TextView publishedTime;
            TextView starCount;
            TextView relativeTime;
            View starGroup;

            ViewHolder(ItemOnlinemoduleBinding binding) {
                super(binding.getRoot());
                root = binding.itemRoot;
                appName = binding.appName;
                appPackageName = binding.appPackageName;
                appDescription = binding.description;
                hint = binding.hint;
                publishedTime = binding.publishedTime;
                starCount = binding.starCount;
                relativeTime = binding.relativeTime;
                starGroup = binding.starGroup;
                if (!ThemeUtil.isMiuixStyle()) {
                    // M3E card matches the reference: smaller title and
                    // summary, divider footer with stars and relative time.
                    appName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
                    appDescription.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
                    binding.cardDivider.setVisibility(View.VISIBLE);
                    binding.m3eFooter.setVisibility(View.VISIBLE);
                    publishedTime.setVisibility(View.GONE);
                }
            }
        }

        class ModuleFilter extends Filter {
            private final List<OnlineModule> modules;
            private final int generation;
            private final int queryGeneration;

            ModuleFilter(List<OnlineModule> modules, int generation, int queryGeneration) {
                this.modules = modules;
                this.generation = generation;
                this.queryGeneration = queryGeneration;
            }

            private boolean lowercaseContains(String s, String filter) {
                return !TextUtils.isEmpty(s) && s.toLowerCase().contains(filter);
            }

            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                FilterResults filterResults = new FilterResults();
                ArrayList<OnlineModule> filtered = new ArrayList<>();
                String filter = constraint.toString().toLowerCase();
                for (OnlineModule info : modules) {
                    if (lowercaseContains(info.getDescription(), filter) ||
                            lowercaseContains(info.getName(), filter) ||
                            lowercaseContains(info.getSummary(), filter)) {
                        filtered.add(info);
                    }
                }
                filterResults.values = filtered;
                filterResults.count = filtered.size();
                return filterResults;
            }

            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                if (!isCurrentAdapter() || generation != refreshGeneration
                        || queryGeneration != filterGeneration || modules != fullList) return;
                //noinspection unchecked
                setLoaded((List<OnlineModule>) results.values, true);
            }
        }
    }
}
