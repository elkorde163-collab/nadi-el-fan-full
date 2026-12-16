# Add project specific ProGuard rules here.
# Keep Agora RTC SDK native and callback classes intact for release builds
-keep class io.agora.** { *; }
-dontwarn io.agora.**
