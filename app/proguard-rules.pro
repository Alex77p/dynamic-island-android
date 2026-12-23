# Keep services referenced from the manifest and their lifecycle callbacks.
-keep class com.ajit.dynamicisland.service.IslandAccessibilityService { *; }
-keep class com.ajit.dynamicisland.service.IslandNotificationListener { *; }
-keep class com.ajit.dynamicisland.service.** { *; }

# Keep the cross-process AIDL interfaces and generated Binder stubs/proxies.
-keep class com.ajit.dynamicisland.sdk.IIslandHost { *; }
-keep class com.ajit.dynamicisland.sdk.IIslandModule { *; }
-keep interface com.ajit.dynamicisland.sdk.IIslandHost { *; }
-keep interface com.ajit.dynamicisland.sdk.IIslandModule { *; }
-keep class com.ajit.dynamicisland.sdk.** { *; }
