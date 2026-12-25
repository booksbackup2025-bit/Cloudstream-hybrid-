# Keep CloudStream dynamic plugin loading and reflection entrypoints safe under R8
-keep class com.lagradost.cloudstream3.** { *; }
-keep interface com.lagradost.cloudstream3.** { *; }
-keep @com.lagradost.cloudstream3.plugins.CloudstreamPlugin class * { *; }
-keep class app.nuvio.cloudstream.runtime.** { *; }
-keep class app.nuvio.core.model.** { *; }
