package local.pixelagent.codex;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * While typing, commit only the active text. A full workspace commit atomically
 * advances the generation, invalidating an older edit even if Android kills
 * the process between the two preference writes. Backups use the merged view.
 */
final class WorkspaceStore {
    private final SharedPreferences state,typing;
    private boolean current;
    WorkspaceStore(Context context){
        state=context.getSharedPreferences("workspace",0);
        typing=context.getSharedPreferences("draft-edits",0);
    }
    synchronized boolean write(String json){
        // Skip a redundant fsync only after a successful full commit and
        // with no draft to invalidate, even if the draft text was reverted.
        if(current&&!typing.contains("edit")&&json!=null&&json.equals(state.getString("state",null)))return true;
        current=false;
        long generation=state.getLong("generation",0)+1;
        if(!state.edit().putLong("generation",generation).putString("state",json).commit())return false;
        if(typing.contains("edit"))typing.edit().clear().apply();
        current=true;
        return true;
    }
    synchronized boolean draft(String patch){
        if(!current)return false;
        return typing.edit().putString("edit",patch)
            .putLong("generation",state.getLong("generation",0)).commit();
    }
    synchronized String read(){
        String base=state.getString("state",null);
        String edit=typing.getString("edit",null);
        if(base==null||edit==null||state.getLong("generation",0)!=typing.getLong("generation",-1))return base;
        try{
            JSONObject patch=new JSONObject(edit),workspace=new JSONObject(base);
            int index=patch.getInt("project");
            if(index!=workspace.getInt("pid"))return base;
            JSONObject project=workspace.getJSONArray("projects").getJSONObject(index);
            if(!project.getString("cwd").equals(patch.getString("cwd")))return base;
            String id=patch.getString("chat");
            JSONObject owner=project;
            if(!id.isEmpty()){
                owner=null;
                JSONArray chats=project.getJSONArray("chats");
                for(int i=0;i<chats.length();i++){
                    JSONObject row=chats.getJSONObject(i);
                    if(id.equals(row.optString("id"))){owner=row;break;}
                }
                if(owner==null)return base;
            }
            owner.put(id.isEmpty()?"homeDraft":"draft",patch.getString("text"));
            owner.put("draftTouched",patch.getLong("time"));
            return workspace.toString();
        }catch(JSONException invalid){return base;}
    }
}
