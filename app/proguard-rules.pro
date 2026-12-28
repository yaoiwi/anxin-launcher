# 安心桌面（io.github.yaoiwi.anxinlauncher）Release R8 规则
# 目标：压缩体积的同时保证 Manifest 声明组件、系统服务回调与 Compose 运行不受影响。

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# 系统通过 Manifest / Binder 反射实例化的组件，保留类名与公共无参构造
-keep public class * extends android.app.Activity {
    public <init>();
}
-keep public class * extends android.app.Service {
    public <init>();
}
-keep public class * extends android.content.BroadcastReceiver {
    public <init>();
}
-keep public class * extends android.accessibilityservice.AccessibilityService {
    public <init>();
}
-keep public class * extends android.service.notification.NotificationListenerService {
    public <init>();
}

# 原生方法声明（若后续引入）
-keepclasseswithmembernames class * {
    native <methods>;
}

# 本应用不反射调用自身类；org.json / ElderBackup 全部走公开 API，无需额外 keep。
# 不使用 Gson / Moshi / kotlinx.serialization，无反射序列化风险。
