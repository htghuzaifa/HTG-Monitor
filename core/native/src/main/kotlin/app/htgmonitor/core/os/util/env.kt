package app.htgmonitor.core.os.util

fun isDev() = System.getenv("env") == "dev"