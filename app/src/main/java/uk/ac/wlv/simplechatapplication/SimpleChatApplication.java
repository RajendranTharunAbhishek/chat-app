package uk.ac.wlv.simplechatapplication;

import android.app.Application;

import uk.ac.wlv.simplechatapplication.utils.ChatRepository;
import uk.ac.wlv.simplechatapplication.utils.NetworkUtils;

public class SimpleChatApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Initialize SQLite Database and ChatRepository with application context
        ChatRepository.getInstance().init(this);

        // Listen for network changes (e.g. mobile data turning ON) to automatically send pending messages
        NetworkUtils.registerNetworkCallback(this, new NetworkUtils.NetworkChangeListener() {
            @Override
            public void onNetworkAvailable() {
                ChatRepository.getInstance().sendPendingMessages();
            }

            @Override
            public void onNetworkLost() {
                // Offline mode active
            }
        });
    }
}
