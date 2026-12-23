# The libraries bring their own rules (the Rust core and JNA included).

# Guava, which the camera brings, names annotations that only its build uses.
-dontwarn com.google.j2objc.annotations.**

# An error goes to Crashlytics with its type in the place of its message (ScrubbedError): it has to be readable there.
-keepnames class * extends java.lang.Throwable
