# No keep rules: the app must run with only the rules the SDK ships, like an integrator's app.
# Line numbers stay so R8 retrace can read crash stack traces with the build's mapping.txt.
-keepattributes SourceFile,LineNumberTable
-repackageclasses ''
