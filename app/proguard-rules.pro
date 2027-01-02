# Keep Gson repo model classes and serialized fields
-keep class org.lsposed.manager.repo.model.** { *; }
-keep class org.lsposed.manager.repo.RepoLoader$ModuleListPage { *; }

# Keep manager entrypoints and parasitic-mode host contract
-keep class org.lsposed.manager.App { *; }
-keep class org.lsposed.manager.ui.activity.MainActivity { *; }
-keep class org.lsposed.manager.Constants { *; }
-keep class org.lsposed.manager.receivers.LSPManagerServiceHolder { *; }

# Keep AIDL manager service interface and stubs
-keep interface org.lsposed.lspd.ILSPManagerService { *; }
-keep class org.lsposed.lspd.ILSPManagerService$Stub { *; }
-keep class org.lsposed.lspd.ILSPManagerService$Stub$Proxy { *; }
-keep class org.lsposed.lspd.models.** { *; }
