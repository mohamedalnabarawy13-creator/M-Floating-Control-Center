# M FLOATING ProGuard / R8 keep rules
-keep class com.example.system.MDeviceAdminReceiver { *; }
-keep class com.example.overlay.FloatingOverlayService { *; }
-keep class com.example.recording.ScreenRecordService { *; }
-keep class com.example.recording.ScreenCaptureRequestActivity { *; }
-keep class com.example.system.SplitScreenAccessibilityService { *; }
-keepattributes SourceFile,LineNumberTable
