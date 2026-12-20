package com.nocta.satpamlobby;

import android.app.Application;

import com.nocta.satpamlobby.util.Session;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Session.init(this);
    }
}
