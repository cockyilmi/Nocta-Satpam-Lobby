package com.nocta.satpamlobby;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.nocta.satpamlobby.ui.EnhanceFragment;
import com.nocta.satpamlobby.ui.LobbyFragment;
import com.nocta.satpamlobby.ui.TiktokFragment;

/**
 * Host aktivitas tunggal untuk 3 fitur utama (native, tanpa WebView):
 * Generator Lobby, TikTok Downloader, HD Enhance - dipilih lewat bottom nav.
 */
public class MainActivity extends AppCompatActivity {

    private final Fragment lobbyFragment = new LobbyFragment();
    private final Fragment tiktokFragment = new TiktokFragment();
    private final Fragment enhanceFragment = new EnhanceFragment();
    private Fragment activeFragment = lobbyFragment;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        FragmentManager fm = getSupportFragmentManager();
        if (savedInstanceState == null) {
            fm.beginTransaction()
                    .add(R.id.fragmentContainer, enhanceFragment, "enhance").hide(enhanceFragment)
                    .add(R.id.fragmentContainer, tiktokFragment, "tiktok").hide(tiktokFragment)
                    .add(R.id.fragmentContainer, lobbyFragment, "lobby")
                    .commit();
        }

        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            Fragment target;
            int id = item.getItemId();
            if (id == R.id.nav_tiktok) target = tiktokFragment;
            else if (id == R.id.nav_enhance) target = enhanceFragment;
            else target = lobbyFragment;
            switchTo(target);
            return true;
        });
    }

    private void switchTo(Fragment target) {
        if (target == activeFragment) return;
        FragmentTransaction tx = getSupportFragmentManager().beginTransaction();
        tx.hide(activeFragment);
        tx.show(target);
        tx.commit();
        activeFragment = target;
    }
}
