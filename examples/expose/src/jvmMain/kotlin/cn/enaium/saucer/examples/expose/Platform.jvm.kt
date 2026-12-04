package cn.enaium.saucer.examples.expose

actual fun platformName(): String = "JVM " + System.getProperty("os.name")
