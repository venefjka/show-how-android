package app.showhow.data.repo

fun interface Clock {
    fun now(): Long

    companion object {
        val System = Clock { java.lang.System.currentTimeMillis() }
    }
}

fun interface IdGenerator {
    fun next(): String

    companion object {
        val Uuid = IdGenerator { java.util.UUID.randomUUID().toString() }
    }
}
