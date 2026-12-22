# Kavach — system जिन classes को नाम से बुलाता है (manifest से) वो R8 अपने-आप रखता है।
# Extra safety:
-keep class com.ravi.kavach.GuardService { *; }
-keep class com.ravi.kavach.AdminReceiver { *; }
-keep class com.ravi.kavach.WatchdogJob { *; }
-keep class com.ravi.kavach.BootReceiver { *; }
-keep class com.ravi.kavach.InstallResultReceiver { *; }
-keep class com.ravi.kavach.ProtectionService { *; }
-keep class com.ravi.kavach.DnsVpnService { *; }
