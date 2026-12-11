package uk.ac.wlv.simplechatapplication.utils;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

public class NetworkUtils {

    public interface NetworkChangeListener {
        void onNetworkAvailable();
        void onNetworkLost();
    }

    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    /**
     * Checks if the device has an active internet connection (mobile data or Wi-Fi).
     */
    public static boolean isConnected(Context context) {
        if (context == null) return false;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;

            Network activeNetwork = cm.getActiveNetwork();
            if (activeNetwork == null) return false;

            NetworkCapabilities capabilities = cm.getNetworkCapabilities(activeNetwork);
            if (capabilities == null) return false;

            return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Registers a system network callback to detect when mobile data or Wi-Fi turns ON or OFF.
     */
    public static void registerNetworkCallback(Context context, NetworkChangeListener listener) {
        if (context == null || listener == null) return;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;

            ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    mainHandler.post(listener::onNetworkAvailable);
                }

                @Override
                public void onLost(Network network) {
                    mainHandler.post(listener::onNetworkLost);
                }
            };

            cm.registerDefaultNetworkCallback(callback);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
