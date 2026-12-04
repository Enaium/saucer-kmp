package cn.enaium.saucer.examples.desktop

actual fun platformName(): String = "JVM " + System.getProperty("os.name")
