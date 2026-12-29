package app.grilletv.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities

/** État du réseau, limité à ce dont l'application a besoin. */
class Connection(context: Context) {

    private val manager = context.getSystemService(ConnectivityManager::class.java)

    val isOnline: Boolean
        get() = manager?.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    /** Vrai en données mobiles ou sur un partage de connexion. */
    val isMetered: Boolean get() = manager?.isActiveNetworkMetered ?: false

    /** Appelle [onAvailable] chaque fois que le réseau revient. Renvoie de quoi arrêter l'écoute. */
    fun watch(onAvailable: () -> Unit): () -> Unit {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = onAvailable()
        }
        return try {
            manager?.registerDefaultNetworkCallback(callback)
            ({ manager?.unregisterNetworkCallback(callback) })
        } catch (e: RuntimeException) {
            // Certains appareils limitent le nombre d'écoutes : on se passera de la reprise immédiate.
            ({})
        }
    }
}
