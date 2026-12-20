package com.nocta.satpamlobby.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.nocta.satpamlobby.R;

/** Menu Quotes: berisi IQC Generator dan Editor Foto Miring. */
public class QuotesFragment extends BaseFragment {

    private static final String TAG_IQC = "q_iqc";
    private static final String TAG_MIRING = "q_miring";
    private static final String KEY = "quote_tab";

    private Button tabIqc, tabMiring;
    private int current = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_quotes, container, false);
        if (savedInstanceState != null) current = savedInstanceState.getInt(KEY, 0);
        tabIqc = root.findViewById(R.id.quoteTabIqc);
        tabMiring = root.findViewById(R.id.quoteTabMiring);
        tabIqc.setOnClickListener(v -> select(0));
        tabMiring.setOnClickListener(v -> select(1));
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        FragmentManager fm = getChildFragmentManager();
        Fragment iqc = fm.findFragmentByTag(TAG_IQC);
        Fragment miring = fm.findFragmentByTag(TAG_MIRING);
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        if (iqc == null) {
            iqc = new IqcFragment();
            tx.add(R.id.quoteContainer, iqc, TAG_IQC);
        }
        if (miring == null) {
            miring = new MiringFragment();
            tx.add(R.id.quoteContainer, miring, TAG_MIRING);
        }
        if (current == 0) tx.show(iqc).hide(miring); else tx.show(miring).hide(iqc);
        tx.commit();
        markTabs();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY, current);
    }

    private void markTabs() {
        tabIqc.setSelected(current == 0);
        tabMiring.setSelected(current == 1);
    }

    private void select(int index) {
        if (index == current) return;
        current = index;
        FragmentManager fm = getChildFragmentManager();
        Fragment iqc = fm.findFragmentByTag(TAG_IQC);
        Fragment miring = fm.findFragmentByTag(TAG_MIRING);
        if (iqc == null || miring == null) return;
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        if (index == 0) tx.show(iqc).hide(miring); else tx.show(miring).hide(iqc);
        tx.commit();
        markTabs();
    }
}
