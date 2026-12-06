-keep class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

-keep class com.metrogram.app.model.** { *; }
-keep class com.metrogram.app.net.** { *; }
-keep class com.metrogram.app.MetrogramNotifyService
-keep class com.metrogram.app.MetroAudioService
-keep class com.metrogram.app.NotificationActionReceiver

-keep class com.airbnb.lottie.** { *; }
-dontwarn com.airbnb.lottie.**

-keep class io.github.jaredmdobson.concentus.** { *; }
-dontwarn io.github.jaredmdobson.concentus.**

-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

-keepattributes Signature,InnerClasses,EnclosingMethod
-dontwarn java.lang.invoke.**
-dontwarn javax.annotation.**
-dontwarn okio.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
