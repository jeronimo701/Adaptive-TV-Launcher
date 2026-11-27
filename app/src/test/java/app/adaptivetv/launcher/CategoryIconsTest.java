package app.adaptivetv.launcher;

import org.json.JSONObject;
import org.json.JSONException;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class CategoryIconsTest {
    private JSONObject sample()throws Exception{return new JSONObject(SettingsBackup.create(Map.of(),Category.defaults(),Map.of()));}
    @Test public void thirtyUniqueVectorsHaveSupportedCommandsAndCoordinates(){
        assertEquals(30,CategoryIcons.ALL.length);Set<String> ids=new HashSet<>();
        for(String[] icon:CategoryIcons.ALL){assertTrue(ids.add(icon[0]));assertFalse(icon[1].isEmpty());
            for(String layer:icon[2].split("\\|")){StringTokenizer tokens=new StringTokenizer(layer);assertEquals("M",tokens.nextToken());tokens=new StringTokenizer(layer);
                while(tokens.hasMoreTokens()){String command=tokens.nextToken();int count;switch(command){case "M":case "L":count=2;break;case "Q":count=4;break;case "C":count=6;break;case "Z":count=0;break;default:throw new AssertionError(command);}
                    for(int n=0;n<count;n++){float value=Float.parseFloat(tokens.nextToken());assertTrue(value>=0&&value<=48);}
                }
            }
        }
    }
    @Test public void defaultsRemainStableForBuiltInAndCustomCategories(){assertEquals("tv",CategoryIcons.resolve("tv",""));assertEquals("apps",CategoryIcons.resolve("custom",""));assertEquals("music",CategoryIcons.resolve("tv","music"));assertEquals("tv",CategoryIcons.resolve("tv","unknown"));}
    @Test public void selectedIconSurvivesBackupAndCanBeResetOrDeleted()throws Exception{
        JSONObject root=AdminConfig.edit(sample(),new JSONObject().put("action","categoryIcon").put("category","tv").put("icon","music"),Set.of());
        assertEquals("music",SettingsBackup.validate(root.toString()).getJSONObject("launcher").getString("categoryIcon:tv"));
        JSONObject reset=AdminConfig.edit(root,new JSONObject().put("action","categoryIcon").put("category","tv").put("icon",""),Set.of());assertFalse(reset.getJSONObject("launcher").has("categoryIcon:tv"));
        JSONObject deleted=AdminConfig.edit(root,new JSONObject().put("action","categoryDelete").put("category","tv"),Set.of());assertFalse(deleted.getJSONObject("launcher").has("categoryIcon:tv"));
        assertEquals("music",root.getJSONObject("launcher").getString("categoryIcon:tv"));
    }
    @Test(expected=JSONException.class) public void unknownIconIsRejected()throws Exception{AdminConfig.edit(sample(),new JSONObject().put("action","categoryIcon").put("category","tv").put("icon","missing"),Set.of());}
    @Test(expected=JSONException.class) public void iconForMissingCategoryIsRejectedOnImport()throws Exception{JSONObject root=sample();root.getJSONObject("launcher").put("categoryIcon:missing","tv");SettingsBackup.validate(root.toString());}
}
