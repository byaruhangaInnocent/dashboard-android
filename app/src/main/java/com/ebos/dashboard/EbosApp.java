package com.ebos.dashboard;

import android.app.Application;

public class EbosApp extends Application {

    static {
        System.loadLibrary("sqlcipher");
    }

    private AppContainer container;

    @Override
    public void onCreate() {
        super.onCreate();
        container = new AppContainer(this);
    }

    public AppContainer container() {
        return container;
    }
}
