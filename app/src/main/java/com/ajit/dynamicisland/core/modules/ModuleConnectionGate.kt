package com.ajit.dynamicisland.core.modules

/**
 * Identity-based guard for asynchronous callbacks from replaceable module ServiceConnections.
 * A callback is accepted only while its exact connection object remains the current owner.
 */
internal class ModuleConnectionGate {
    private val current = HashMap<String, Any>()

    @Synchronized
    fun install(packageName: String, connection: Any) {
        current[packageName] = connection
    }

    @Synchronized
    fun isCurrent(packageName: String, connection: Any): Boolean =
        current[packageName] === connection

    @Synchronized
    fun invalidate(packageName: String, connection: Any): Boolean {
        if (current[packageName] !== connection) return false
        current.remove(packageName)
        return true
    }

    @Synchronized
    fun clear() {
        current.clear()
    }
}