package org.telegram.ui;

import android.os.Bundle;
import android.view.View;
import java.util.ArrayList;
import org.telegram.messenger.VibeGramChatPrivacy;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.DialogObject;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;
import org.telegram.tgnet.TLRPC;

public final class VibeGramHiddenChatsActivity extends UniversalFragment {
    private final ArrayList<Long> peers=new ArrayList<>();
    private final int authEpoch;
    private VibeGramHiddenChatsActivity(int epoch){authEpoch=epoch;}
    public static void open(BaseFragment from) {
        VibeGramChatPrivacy.authenticate("Versteckte Chats öffnen",ok->{
            if(!ok||from.isFinished||from.getParentActivity()==null)return;
            VibeGramHiddenChatsActivity f=new VibeGramHiddenChatsActivity(VibeGramChatPrivacy.epoch());
            f.setCurrentAccount(from.getCurrentAccount());
            from.presentFragment(f);
        });
    }
    public static void showRules(BaseFragment from,long peer,Runnable changed) {
        if(from.getParentActivity()==null || peer==0 || DialogObject.isEncryptedDialog(peer))return;
        int account=from.getCurrentAccount(), rules=VibeGramChatPrivacy.rules(account,peer);
        AlertDialog.Builder b=new AlertDialog.Builder(from.getParentActivity());
        b.setTitle("Lokaler Chatschutz (experimentell)");
        b.setMessage("Schützt die normale Chatansicht und blendet auf Wunsch den Chat aus der Chatliste aus. Keine Verschlüsselung. Suche, Widgets, andere Geräte und weitere Ansichten können Informationen zeigen. Änderungen erfordern die Gerätesperre.");
        b.setItems(new CharSequence[]{(rules&VibeGramChatPrivacy.LOCKED)==0?"Chat sperren":"Chatsperre entfernen",(rules&VibeGramChatPrivacy.HIDDEN)==0?"Chat verstecken":"Chat wieder anzeigen"},(dialog,index)->{
            VibeGramChatPrivacy.authenticate("Chatregeln ändern",ok->{
                if(!ok||from.isFinished)return;
                VibeGramChatPrivacy.toggle(account,peer,index==0?VibeGramChatPrivacy.LOCKED:VibeGramChatPrivacy.HIDDEN);
                if(changed!=null)changed.run();
            });
        });
        b.setNegativeButton("Abbrechen",null);
        from.showDialog(b.create());
    }
    @Override protected CharSequence getTitle(){return "Versteckte Chats";}
    @Override public void onPause(){
        if(listView!=null)listView.setVisibility(View.INVISIBLE);
        super.onPause();
    }
    @Override public void onResume(){
        super.onResume();
        if(authEpoch!=VibeGramChatPrivacy.epoch()){if(listView!=null)listView.setVisibility(View.INVISIBLE);finishFragment();return;}
        if(listView!=null && listView.adapter!=null){listView.adapter.update(false);listView.setVisibility(View.VISIBLE);}
    }
    @Override protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        peers.clear();
        if(authEpoch!=VibeGramChatPrivacy.epoch())return;
        items.add(UItem.asHeader("Nur auf diesem Gerät"));
        for(long id:VibeGramChatPrivacy.hidden(currentAccount)){
            if(DialogObject.isEncryptedDialog(id))continue;
            peers.add(id);
            if(id>0 && getMessagesController().getUser(id)!=null || id<0 && getMessagesController().getChat(-id)!=null) {
                UItem item=UItem.asFilterChat(true,id);
                item.id=1000+peers.size()-1;
                items.add(item);
            } else items.add(UItem.asButton(1000+peers.size()-1,"Chat "+id));
        }
        items.add(UItem.asShadow("Chat öffnen oder wieder in der Liste anzeigen. Zum Verstecken: Chatmenü → Lokaler Chatschutz. Kein Schutz außerhalb der normalen Chatansicht."));
    }
    @Override protected void onClick(UItem item, View view,int position,float x,float y) {
        int i=item.id-1000;
        if(i<0||i>=peers.size()||getParentActivity()==null||authEpoch!=VibeGramChatPrivacy.epoch())return;
        long id=peers.get(i);
        AlertDialog.Builder b=new AlertDialog.Builder(getParentActivity());
        b.setTitle("Versteckter Chat");
        b.setItems(new CharSequence[]{"Chat öffnen","Wieder in Chatliste anzeigen"},(dialog,index)->{
            VibeGramChatPrivacy.authenticate("Versteckten Chat verwenden",ok->{
                if(!ok||isFinished)return;
                if(index==0){
                    Bundle args=new Bundle();
                    if(id>0)args.putLong("user_id",id);else args.putLong("chat_id",-id);
                    ChatActivity chat=new ChatActivity(args);chat.setCurrentAccount(currentAccount);presentFragment(chat);
                } else {
                    if((VibeGramChatPrivacy.rules(currentAccount,id)&VibeGramChatPrivacy.HIDDEN)!=0)VibeGramChatPrivacy.toggle(currentAccount,id,VibeGramChatPrivacy.HIDDEN);
                    listView.adapter.update(false);
                }
            });
        });
        b.setNegativeButton("Abbrechen",null);showDialog(b.create());
    }
    @Override protected boolean onLongClick(UItem item,View v,int position,float x,float y){return false;}
}
