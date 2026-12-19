package com.nocta.satpamlobby.ui;

import androidx.fragment.app.Fragment;

import com.nocta.satpamlobby.MainActivity;

/** Helper notifikasi pojok kanan atas + loading overlay yang sama untuk semua menu. */
public abstract class BaseFragment extends Fragment {

    private MainActivity host() {
        return (isAdded() && getActivity() instanceof MainActivity) ? (MainActivity) getActivity() : null;
    }

    protected void ok(String msg) {
        MainActivity a = host();
        if (a != null) a.notifySuccess(msg);
    }

    protected void err(String msg) {
        MainActivity a = host();
        if (a != null) a.notifyError(msg);
    }

    protected void loading(String msg) {
        MainActivity a = host();
        if (a != null) a.showLoading(msg);
    }

    protected void loadingOff() {
        MainActivity a = host();
        if (a != null) a.hideLoading();
    }
}
