package org.telegram.ui;

import android.content.SharedPreferences;
import android.view.View;
import java.util.ArrayList;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.VibeGramAdvanced;
import org.telegram.messenger.VibeGramFonts;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.ui.Components.VibeGramSnowOverlay;

public final class VibeGramAlkuStyleActivity extends UniversalFragment {
    private SharedPreferences prefs() { return VibeGramSnowOverlay.preferences(org.telegram.messenger.ApplicationLoader.applicationContext); }
    @Override protected CharSequence getTitle() { return "VibeGram Design"; }
    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader("Schriftarten"));
        for(int i=0;i<VibeGramFonts.LABELS.length;i++) items.add(UItem.asCheck(100+i,VibeGramFonts.LABELS[i]).setChecked(VibeGramFonts.selected()==i));
        items.add(UItem.asShadow("Ändert regulären Nachrichtentext und Telegram-Schriften mit Fettschrift-Helfer. App neu starten, damit alte Layouts neu aufgebaut werden."));
        items.add(UItem.asHeader("Schneefall"));
        items.add(UItem.asCheck(1,"Animierter Schneefall").setChecked(prefs().getBoolean("snow",false)));
        if(prefs().getBoolean("snow",false)) {
            items.add(UItem.asHeader("Dichte"));
            items.add(UItem.asIntSlideView(1,15,prefs().getInt("snow_density",55),100,v->v+"",v->prefs().edit().putInt("snow_density",v).apply()));
            items.add(UItem.asHeader("Geschwindigkeit"));
            items.add(UItem.asIntSlideView(1,25,prefs().getInt("snow_speed",100),200,v->v+"%",v->prefs().edit().putInt("snow_speed",v).apply()));
        }
        items.add(UItem.asHeader("Navigation"));
        items.add(UItem.asCheck(2,"Anrufe statt Einstellungen in der Leiste").setChecked(UserConfig.getInstance(currentAccount).showCallsTab));
        items.add(UItem.asCheck(3,"News-/Kontakte-Tab aus der Leiste entfernen").setChecked(VibeGramAdvanced.enabled("alku_hide_secondary_tab")));
        items.add(UItem.asShadow("Chat und Profil bleiben sichtbar. News/Kontakte bleiben über Wisch-Navigation erreichbar; es wird nur der Button ausgeblendet."));
    }
    @Override protected void onClick(UItem item, View view,int position,float x,float y) {
        if(item.id>=100 && item.id<100+VibeGramFonts.LABELS.length) {
            VibeGramFonts.select(item.id-100);
        } else if(item.id==1) {
            prefs().edit().putBoolean("snow",!prefs().getBoolean("snow",false)).apply();
        } else if(item.id==2) {
            UserConfig u=UserConfig.getInstance(currentAccount);
            u.setShowCallsTab(!u.showCallsTab);
            NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.callTabsVisibleToggled);
        } else if(item.id==3) {
            VibeGramAdvanced.set("alku_hide_secondary_tab",!VibeGramAdvanced.enabled("alku_hide_secondary_tab"));
        } else return;
        listView.adapter.update(false);
    }
    @Override protected boolean onLongClick(UItem item,View v,int position,float x,float y) { return false; }
}
