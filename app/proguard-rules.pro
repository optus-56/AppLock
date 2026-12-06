# Activities, services and receivers referenced from the manifest keep their names.
-keep class com.lockly.app.MainActivity { *; }
-keep class com.lockly.app.ui.lockscreen.LockActivity { *; }
-keep class com.lockly.app.monitoring.AppMonitorService { *; }
-keep class com.lockly.app.monitoring.BootReceiver { *; }

# Kotlin coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
