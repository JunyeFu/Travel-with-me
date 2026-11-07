package me.travel.journal.repairs;
import android.app.Instrumentation;
import android.os.Bundle;
import java.nio.file.Files;
import java.io.File;
import org.json.*;
import me.travel.journal.JournalKt;
import me.travel.journal.DayPlanKt;
import me.travel.journal.RouteMapKt;
import me.travel.journal.Road;
import org.osmdroid.util.GeoPoint;

public class ProbeInstrumentation extends Instrumentation {
    void check(JSONArray results,String id,boolean passed,Object observed) throws Exception {
        results.put(new JSONObject().put("id",id).put("passed",passed).put("observed",observed));
    }
    boolean rejects(String text) {
        try { JournalKt.parse(text); return false; } catch(IllegalArgumentException error) { return true; }
    }
    boolean rejectsRoad(String text,String mode) throws Exception {
        try { RouteMapKt.parseRoad(new JSONObject(text),mode); return false; } catch(IllegalArgumentException error) { return true; }
    }
    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }
    @Override public void onStart() {
        JSONArray results = new JSONArray();
        try {
            File dir=getTargetContext().getFilesDir();
            JSONArray cases=new JSONArray(new String(Files.readAllBytes(new File(dir,"day-cases.json").toPath()),java.nio.charset.StandardCharsets.UTF_8));
            for(int i=0;i<cases.length();i++) {
                JSONObject c=cases.getJSONObject(i), day=c.getJSONObject("day");
                JSONObject trip=new JSONObject().put("id","t").put("title","时间测试").put("city","北京")
                    .put("locations",new JSONObject("{\"s\":{\"name\":\"酒店\",\"lnglat\":[116.3,39.9]},\"m\":{\"name\":\"博物馆\",\"lnglat\":[116.4,39.95]}}"))
                    .put("days",new JSONArray().put(day)).put("unscheduled",new JSONArray());
                JSONObject workspace=new JSONObject().put("trips",new JSONArray().put(trip)).put("activeTripId","t");
                boolean accepted=true;
                try { JournalKt.parse(workspace.toString()); } catch(IllegalArgumentException error) { accepted=false; }
                JSONObject actual=DayPlanKt.evaluateDayPlan(day), expected=c.getJSONObject("expected");
                boolean passed=accepted==c.getBoolean("accepted");
                for(String key:new String[]{"status","completion","conflicts"}) passed &= actual.get(key).toString().equals(expected.get(key).toString());
                results.put(new JSONObject().put("id",c.getString("id")).put("passed",passed).put("accepted",accepted).put("actual",actual).put("expected",expected).put("summary",DayPlanKt.describeDayPlan(day,actual)));
            }
            JSONObject empty=JournalKt.parse("{\"trips\":[],\"activeTripId\":null}");
            check(results,"F9-empty-roundtrip",JournalKt.parse(JournalKt.export(empty)).getJSONArray("trips").length()==0 && empty.isNull("activeTripId"),empty);
            JSONArray four=new JSONArray();for(int i=0;i<4;i++)four.put(JournalKt.trip("Trip","北京"));
            check(results,"F9-capacity",rejects(new JSONObject().put("trips",four).toString()),four.length());
            JSONObject facts=new JSONObject("{\"arrival\":540,\"duration\":{\"min\":60,\"max\":90},\"fixedCandidate\":550,\"transport\":{\"mode\":\"walking\"},\"startTransport\":{\"mode\":\"driving\"},\"quote\":\"原文\"}");
            JSONObject draft=JournalKt.guideDraft(new JSONObject().put("events",new JSONArray().put(new JSONObject().put("place_name","Museum").put("day",1).put("time_facts",facts))),"北京");
            JSONObject before=draft.getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0);
            JSONObject confirmed=JournalKt.confirmGuideDraft(draft);
            JSONObject after=confirmed.getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0);
            check(results,"F1-guide-facts-and-confirmation",before.getJSONObject("sourceFacts").toString().equals(facts.toString()) && !before.has("visit") && after.getJSONObject("visit").getDouble("min")==60 && after.getJSONObject("visit").getDouble("max")==90 && after.getJSONObject("visit").getString("source").equals("guide") && !after.has("fixedStart"),confirmed);
            JSONObject restored=JournalKt.parse(JournalKt.export(new JSONObject().put("activeTripId",confirmed.getString("id")).put("trips",new JSONArray().put(confirmed))));
            JSONObject restoredEvent=restored.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0);
            check(results,"F1-facts-export-import",restoredEvent.getJSONObject("sourceFacts").toString().equals(facts.toString()) && restoredEvent.getJSONObject("visit").getString("source").equals("guide") && !restoredEvent.has("fixedStart"),restoredEvent);
            JSONObject modeEvent=new JSONObject().put("sourceFacts",new JSONObject().put("transport",new JSONObject().put("mode","driving")));
            boolean guideMode=JournalKt.eventMode(modeEvent).equals("driving");
            modeEvent.put("routeToNext",new JSONObject().put("manual",true).put("mode","riding"));
            check(results,"F1-manual-mode-priority",guideMode && JournalKt.eventMode(modeEvent).equals("riding"),modeEvent);
            JSONArray events=new JSONArray();Object[] days={30,31,0,-1,1.5,"2"};for(int i=0;i<days.length;i++)events.put(new JSONObject().put("place_name","Place"+i).put("day",days[i]).put("source_quote","quote"+i));
            JSONObject bounded=JournalKt.guideDraft(new JSONObject().put("events",events),"北京");
            check(results,"F2-day-bounds",bounded.getJSONArray("days").length()==2 && bounded.getJSONArray("unscheduled").length()==4 && bounded.getJSONArray("unscheduled").getJSONObject(0).getString("sourceQuote").equals("quote1"),bounded);
            check(results,"F3-coordinate-range",RouteMapKt.xy(new JSONObject("{\"lnglat\":[999,999]}"))==null && RouteMapKt.xy(new JSONObject("{\"lnglat\":[0,0]}"))!=null && RouteMapKt.xy(new JSONObject("{\"lnglat\":[180,90]}"))!=null,"999 rejected, zero and geographic bounds accepted");
            JSONObject trip=JournalKt.trip("Coordinates","北京");trip.getJSONObject("locations").put("bad",new JSONObject("{\"name\":\"bad\",\"lnglat\":[999,999]}"));
            check(results,"F3-invalid-import",rejects(new JSONObject().put("trips",new JSONArray().put(trip)).toString()),trip);
            JSONObject loc=new JSONObject();boolean rejected=false;try{JournalKt.applyPlace(loc,new JSONObject("{\"name\":\"bad\",\"location\":\"999,999\"}"));}catch(IllegalArgumentException error){rejected=true;}
            check(results,"F3-invalid-poi",rejected && loc.length()==0,loc);
            check(results,"F4-missing-rail",rejectsRoad("{\"transits\":[{\"duration\":3600,\"distance\":10000,\"segments\":[{\"railway\":{\"name\":\"G1\"}}]}]}","transit"),"no false real route");
            String polyline="116.3,39.9;116.4,39.95";
            Road complete=RouteMapKt.parseRoad(new JSONObject("{\"transits\":[{\"duration\":3600,\"distance\":10000,\"segments\":[{\"railway\":{\"name\":\"G1\",\"polyline\":\""+polyline+"\"}}]}]}"),"transit");
            check(results,"F4-complete-rail",complete.getGeometry().size()==1 && complete.getSeconds()==3600,complete.getGeometry().size());
            Road bus=RouteMapKt.parseRoad(new JSONObject("{\"transits\":[{\"duration\":600,\"distance\":1000,\"segments\":[{\"railway\":{\"name\":[],\"via_stops\":[]},\"bus\":{\"buslines\":[{\"polyline\":\""+polyline+"\"}]}}]}]}"),"transit");
            check(results,"F4-empty-rail-placeholder",bus.getGeometry().size()==1,bus.getGeometry().size());
            check(results,"F4-partial-geometry",rejectsRoad("{\"transits\":[{\"duration\":3600,\"distance\":10000,\"segments\":[{\"bus\":{\"buslines\":[{\"polyline\":\""+polyline+"\"}]}},{\"railway\":{\"name\":\"G1\"}}]}]}","transit"),"complete bus cannot hide missing railway");
            check(results,"F4-missing-walk",rejectsRoad("{\"transits\":[{\"duration\":600,\"distance\":1000,\"segments\":[{\"walking\":{\"distance\":100,\"steps\":[]}}]}]}","transit"),"no false real route");
            Road same=RouteMapKt.road(new GeoPoint(39.9,116.3),new GeoPoint(39.9,116.3),"walking","北京","北京");
            check(results,"F4-same-point",same.getSeconds()==0 && same.getGeometry().isEmpty(),same.getSeconds());
            JSONObject identity=JournalKt.trip("Identity","北京");JSONObject d=identity.getJSONArray("days").getJSONObject(0);
            d.getJSONArray("events").put(new JSONObject("{\"id\":\"e\",\"locationId\":\"missing\"}"));
            check(results,"Q10-dangling-reference",rejects(new JSONObject().put("trips",new JSONArray().put(identity)).toString()),"rejected");
            d.getJSONArray("events").getJSONObject(0).put("locationId","");d.getJSONArray("events").put(new JSONObject("{\"id\":\"e\"}"));
            check(results,"Q10-duplicate-id",rejects(new JSONObject().put("trips",new JSONArray().put(identity)).toString()),"rejected");
            JSONObject imageTrip=JournalKt.trip("Image","北京");imageTrip.getJSONArray("days").getJSONObject(0).getJSONArray("events").put(new JSONObject().put("id","e").put("title","Stop"));
            for(int size:new int[]{4096,16384,65536}){
                char[] chars=new char[size];java.util.Arrays.fill(chars,'测');imageTrip.getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0).put("note",new String(chars));
                JSONObject sample=new JSONObject().put("noteChars",size);
                runOnMainSync(()->{long began=System.nanoTime();try{android.graphics.Bitmap image=JournalKt.renderImage(imageTrip,true,false,false);sample.put("accepted",true);image.recycle();}catch(IllegalArgumentException error){try{sample.put("accepted",false);}catch(Exception ignored){}}catch(Exception error){throw new RuntimeException(error);}finally{try{sample.put("elapsedMs",(System.nanoTime()-began)/1e6);}catch(Exception ignored){}}});
                check(results,"F14-image-"+size,sample.getDouble("elapsedMs")<1000 && sample.getBoolean("accepted")== (size==4096),sample);
            }
            JSONObject imageEvent=imageTrip.getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0);
            imageEvent.put("note","NoteMarker").put("routeToNext",new JSONObject().put("mode","driving"));
            imageTrip.getJSONArray("unscheduled").put(new JSONObject().put("id","u").put("title","UnplannedMarker"));
            android.graphics.Bitmap baseline=JournalKt.renderImage(imageTrip,false,false,false);
            int baseHeight=baseline.getHeight();baseline.recycle();
            boolean[][] options={{true,false,false},{false,true,false},{false,false,true}};
            String[] optionNames={"notes","traffic","unscheduled"};
            for(int i=0;i<options.length;i++){
                boolean[] o=options[i];android.graphics.Bitmap image=JournalKt.renderImage(imageTrip,o[0],o[1],o[2]);
                check(results,"F14-option-"+optionNames[i],image.getHeight()>baseHeight,image.getHeight());image.recycle();
            }
            Files.write(new File(dir,"native-results.json").toPath(),results.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Bundle b=new Bundle();b.putString("results",results.toString());
            boolean passed=true;for(int i=0;i<results.length();i++)passed &= results.getJSONObject(i).getBoolean("passed");
            finish(passed?0:1,b);
        }catch(Exception error){throw new RuntimeException(error);}
    }
}
