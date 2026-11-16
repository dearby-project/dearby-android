# 공용 코어(vendor/dearby-core): 생성된 Kotlin 코드가 JNA로 libdearby_ffi.so를 부른다. JNA는 이름으로 클래스 · 메서드를 찾으므로
# R8로 줄일 때(isMinifyEnabled = true) 지우거나 이름을 바꾸면 안 된다. 지금은 줄이지 않아 쓰이지 않는다
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class io.wid.dearby.core.** { *; }
-dontwarn java.awt.**
