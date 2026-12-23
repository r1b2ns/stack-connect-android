# The libraries bring their own rules (the Rust core and JNA included).

# Guava, which the camera brings, names annotations that only its build uses.
-dontwarn com.google.j2objc.annotations.**
