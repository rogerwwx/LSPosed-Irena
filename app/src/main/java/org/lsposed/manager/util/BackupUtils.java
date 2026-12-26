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

package org.lsposed.manager.util;

import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.lsposed.manager.App;
import org.lsposed.manager.ConfigManager;
import org.lsposed.manager.adapters.AppHelper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public class BackupUtils {
    private static final int VERSION = 3;

    public static void backup(Uri uri) throws JSONException, IOException {
        backup(uri, null);
    }

    public static void backup(Uri uri, String packageName) throws IOException, JSONException {
        JSONObject rootObject = new JSONObject();
        rootObject.put("version", VERSION);
        var modules = ModuleUtil.getInstance().getModules();
        if (modules == null) {
            // Silently writing nothing would look like a successful backup;
            // surface the not-ready state so the caller shows a failure hint.
            throw new IllegalStateException("Module list is still loading, try again later");
        }
        JSONArray modulesArray = new JSONArray();
        for (ModuleUtil.InstalledModule module : modules.values()) {
            if (packageName != null && !module.packageName.equals(packageName)) {
                continue;
            }
            JSONObject moduleObject = new JSONObject();
            moduleObject.put("enable", ModuleUtil.getInstance().isModuleEnabled(module.packageName, module.userId));
            moduleObject.put("package", module.packageName);
            moduleObject.put("userId", module.userId);
            List<AppHelper.ApplicationWithEquals> scope = ConfigManager.getModuleScope(module.packageName);
            JSONArray scopeArray = new JSONArray();
            for (AppHelper.ApplicationWithEquals s : scope) {
                if (s.userId != module.userId) continue;
                JSONObject app = new JSONObject();
                app.put("package", s.packageName);
                app.put("userId", s.userId);
                scopeArray.put(app);
            }
            moduleObject.put("scope", scopeArray);
            modulesArray.put(moduleObject);
        }
        rootObject.put("modules", modulesArray);
        try (GZIPOutputStream gzipOutputStream = new GZIPOutputStream(App.getInstance().getContentResolver().openOutputStream(uri))) {
            gzipOutputStream.write(rootObject.toString().getBytes());
        }
    }

    public static void restore(Uri uri) throws JSONException, IOException {
        restore(uri, null);
    }

    public static void restore(Uri uri, String packageName) throws IOException, JSONException {
        if (!ModuleUtil.getInstance().isModulesLoaded()) {
            // Every entry would look up its module in an empty snapshot and be
            // skipped, so a not-yet-loaded state must fail loudly instead of
            // reporting a restore that did nothing.
            throw new IllegalStateException("Module list is still loading, try again later");
        }
        try (GZIPInputStream gzipInputStream = new GZIPInputStream(App.getInstance().getContentResolver().openInputStream(uri), 32)) {
            StringBuilder string = new StringBuilder();
            try (var os = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int len;
                while ((len = gzipInputStream.read(buffer)) != -1) {
                    os.write(buffer, 0, len);
                }
                string.append(os);
            }
            gzipInputStream.close();
            JSONObject rootObject = new JSONObject(string.toString());
            int version = rootObject.getInt("version");
            if (version == VERSION || version == 2 || version == 1) {
                JSONArray modules = rootObject.getJSONArray("modules");
                for (int i = 0; i < modules.length(); i++) {
                    JSONObject moduleObject = modules.getJSONObject(i);
                    String name = moduleObject.getString("package");
                    if (packageName != null && !name.equals(packageName)) {
                        continue;
                    }
                    int userId = version >= 3 && moduleObject.has("userId") ? moduleObject.getInt("userId") : 0;
                    ModuleUtil.InstalledModule module = ModuleUtil.getInstance().getModule(name, userId);
                    if (module != null) {
                        var enabled = moduleObject.getBoolean("enable");
                        ModuleUtil.getInstance().setModuleEnabled(name, userId, enabled);
                        if (!enabled) continue;
                        JSONArray scopeArray = moduleObject.getJSONArray("scope");
                        HashSet<AppHelper.ApplicationWithEquals> scope = new HashSet<>(ConfigManager.getModuleScope(name));
                        scope.removeIf(app -> app.userId == userId);
                        for (int j = 0; j < scopeArray.length(); j++) {
                            if (version >= 2) {
                                JSONObject app = scopeArray.getJSONObject(j);
                                scope.add(new AppHelper.ApplicationWithEquals(app.getString("package"), app.getInt("userId")));
                            } else {
                                scope.add(new AppHelper.ApplicationWithEquals(scopeArray.getString(j), 0));
                            }
                        }
                        ConfigManager.setModuleScope(name, module.legacy, scope);
                    }
                }
            } else {
                throw new IllegalArgumentException("Unknown backup file version");
            }
        }
    }
}
