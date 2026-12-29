# Keep kotlinx.serialization DTOs used by strict AI JSON parsing
-keepattributes *Annotation*, InnerClasses
-keep class com.vijay.aiphone.ai.RawAiActionDto { *; }
-keep class com.vijay.aiphone.domain.model.ActionPlan { *; }
-keep class com.vijay.aiphone.domain.model.ActionType { *; }
-keep class com.vijay.aiphone.phonecontrol.VijayDeviceAdminReceiver { *; }
