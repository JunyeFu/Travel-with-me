package me.travel.journal.repairs;
import android.app.Instrumentation;
import android.os.Bundle;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import org.json.*;
import me.travel.journal.JournalKt;
import me.travel.journal.DayPlanKt;
import me.travel.journal.RouteMapKt;
import me.travel.journal.Road;
import org.osmdroid.util.GeoPoint;

public class ProbeInstrumentation extends Instrumentation {
    private Bundle arguments;
    void check(JSONArray results,String id,boolean passed,Object observed) throws Exception {
        results.put(new JSONObject().put("id",id).put("passed",passed).put("observed",observed));
    }
    boolean rejects(String text) {
        try { JournalKt.parse(text); return false; } catch(IllegalArgumentException error) { return true; }
    }
    boolean rejectsRoad(String text,String mode) throws Exception {
        try { RouteMapKt.parseRoad(new JSONObject(text),mode); return false; } catch(IllegalArgumentException error) { return true; }
    }
    private String readLiveKey(File pipe) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(pipe), StandardCharsets.UTF_8))) {
            return reader.readLine();
        } catch (IOException error) {
            return null;
        }
    }
    @Override public void onCreate(Bundle b) { super.onCreate(b); arguments=b; start(); }
    @Override public void onStart() {
        JSONArray results = new JSONArray();
        try {
            File dir=getTargetContext().getFilesDir();
            JSONArray selected = null;
            String phase = arguments.getString("phase", "");
            switch (phase) {
                case "preferences": selected=WarmPreferencesChecks.run(getTargetContext());break;
                case "workspace": selected=WarmWorkspaceChecks.run(getTargetContext());break;
                case "theme": selected=WarmThemeChecks.run(this);break;
                case "theme-figma": selected=WarmFigmaChecks.run(this);break;
                case "root-navigation": selected=WarmRootNavigationChecks.run(getTargetContext());break;
                case "root-library-ui": selected=WarmRootNavigationChecks.runLibraryUi(this);break;
                case "root-replacement-ui": selected=WarmRootNavigationChecks.runReplacementUi(this);break;
                case "conversation": selected=WarmConversationChecks.run(getTargetContext());break;
                case "conversation-reopen": selected=WarmConversationChecks.reopen(getTargetContext());break;
                case "artifact": selected=WarmArtifactChecks.run(getTargetContext());break;
                case "artifact-album": selected=WarmArtifactChecks.album(getTargetContext());break;
                case "assessment": selected=WarmAssessmentChecks.run(getTargetContext());break;
                case "dayplan-draft": selected=WarmDayPlanDraftChecks.run(getTargetContext());break;
                case "dayplan-closure": selected=WarmDayPlanDraftChecks.runClosure(getTargetContext());break;
                case "dayplan-live":
                    String webKey = readLiveKey(new File(dir, "qa-dayplan-live/web-key.pipe"));
                    selected = WarmDayPlanDraftChecks.runLive(getTargetContext(), () -> webKey);
                    break;
                case "media": selected=WarmMediaChecks.run(getTargetContext());break;
                case "media-pinch": selected=WarmMediaChecks.pinch(this);break;
                case "media-figma": selected=WarmMediaChecks.figmaUi(this);break;
                case "media-draft-ui": selected=WarmMediaChecks.draftCoverUi(this);break;
                case "media-reopen": selected=WarmMediaChecks.reopen(getTargetContext());break;
                case "media-invalidation": selected=WarmMediaChecks.invalidation(getTargetContext());break;
                case "media-invalidation-reopen": selected=WarmMediaChecks.invalidationReopen(getTargetContext());break;
                case "library": selected=WarmLibraryChecks.run(getTargetContext());break;
                case "library-figma-ui": selected=WarmLibraryFigmaChecks.run(this);break;
                case "library-figma-supplement": selected=WarmLibraryFigmaChecks.runSupplement(this);break;
                case "library-import-recovery": selected=WarmLibraryFigmaChecks.runImportRecovery(this);break;
                case "library-live":
                    String deepSeekKey = readLiveKey(new File(dir, "qa-library-live/deepseek-key.pipe"));
                    String libraryWebKey = readLiveKey(new File(dir, "qa-library-live/web-key.pipe"));
                    selected = WarmLibraryLiveChecks.run(getTargetContext(), arguments.getString("model", ""),
                        () -> deepSeekKey, () -> libraryWebKey);
                    break;
                case "library-live-poi":
                    String poiWebKey = readLiveKey(new File(dir, "qa-library-live/web-key.pipe"));
                    selected = WarmLibraryLiveChecks.runPoi(getTargetContext(), arguments.getString("runId", ""),
                        () -> poiWebKey);
                    break;
                case "agent": selected=WarmAgentRunnerChecks.run(getTargetContext());break;
                case "agent-capability": selected=WarmAgentCapabilityChecks.run(getTargetContext());break;
                case "agent-capability-rework": selected=WarmAgentCapabilityChecks.runRework(getTargetContext());break;
                case "capability-parity": selected=WarmCapabilityParityChecks.run(getTargetContext());break;
                case "capability-parity-draft-rework": selected=WarmCapabilityParityChecks.runDraftRework(getTargetContext());break;
                case "capability-parity-sdk-root": selected=WarmCapabilityParityChecks.runSdkRoot(this);break;
                case "explore": selected=WarmExploreChecks.run(getTargetContext());break;
                case "explore-bubble-ui": selected=WarmExploreChecks.runBubbleUi(this);break;
                case "explore-rework-seed": selected=WarmExploreReworkChecks.seedUi(getTargetContext());break;
                case "explore-rework-place": selected=WarmExploreReworkChecks.placeUi(this);break;
                case "explore-rework-restore-seed":
                    selected=WarmExploreReworkChecks.seedNextRestore(getTargetContext(), arguments.getString("operation"));
                    break;
                case "library-ui-seed": selected=WarmExploreChecks.prepareLibraryUi(this);break;
                case "map": selected=WarmMapChecks.run(getTargetContext());break;
                case "sdk-search-probe": selected=WarmSdkAuthProbe.run(getTargetContext(), "true".equals(arguments.getString("reject")));break;
                case "map-reopen": selected=WarmMapChecks.reopen(getTargetContext());break;
                case "dayroute": selected=WarmDayRouteChecks.run(getTargetContext());break;
                case "dayroute-verified-capability": {
                    selected = WarmCapabilityParityChecks.runVerifiedRoute(getTargetContext());
                    JSONArray agentResults = WarmAgentCapabilityChecks.runVerifiedRoute(getTargetContext());
                    for (int i = 0; i < agentResults.length(); i++) selected.put(agentResults.getJSONObject(i));
                    break;
                }
                case "dayjourney": selected=WarmDayJourneyChecks.run(getTargetContext());break;
                case "dayjourney-reopen": selected=WarmDayJourneyChecks.reopen(getTargetContext());break;
                case "settings": selected=WarmSettingsChecks.run(this);break;
                case "warm-inputs": selected=WarmInputChecks.run(this);break;
                case "settings-ui": selected=WarmSettingsChecks.runUi(this);break;
                case "settings-reopen": selected=WarmSettingsChecks.reopen(getTargetContext());break;
                case "service-setup":
                    File setupPipe = WarmServiceSetup.pipe(getTargetContext(), arguments.getString("setupId", ""));
                    selected = WarmServiceSetup.apply(getTargetContext(), readLiveKey(setupPipe));
                    break;
                case "itinerary": selected=WarmItineraryChecks.run(this);break;
                case "itinerary-ui": selected=WarmItineraryChecks.runUi(this);break;
                case "itinerary-figma": selected=WarmItineraryChecks.runFigmaUi(this);break;
                case "itinerary-scroll-ui": selected=WarmItineraryChecks.runScrollUi(this);break;
                case "itinerary-large-ui": selected=WarmItineraryChecks.runLargeUi(this);break;
                case "backup": selected=WarmBackupChecks.run(getTargetContext());break;
                case "backup-crash-stage": WarmBackupChecks.pauseAfterCoreWrite(getTargetContext());return;
                case "backup-crash-reopen": selected=WarmBackupChecks.reopenAfterProcessDeath(getTargetContext());break;
                case "credentials": selected=WarmCredentialChecks.run(getTargetContext());break;
                case "credential-sdk": selected=WarmCredentialSdkChecks.run(getTargetContext());break;
                case "deepseek": selected=WarmDeepSeekChecks.run();break;
                case "deepseek-live": selected=WarmDeepSeekLiveChecks.run(getTargetContext());break;
                case "amap": selected=WarmAmapChecks.run();break;
                case "navigation":
                    selected=new JSONArray();
                    for(java.util.Map.Entry<String,Boolean> item : WarmNavigationChecks.run().entrySet())
                        check(selected,item.getKey(),item.getValue(),"pure protocol");
                    break;
            }
            if (selected != null) {
                String resultName;
                switch (phase) {
                    case "dayplan-live": resultName = "qa-dayplan-live/results.json"; break;
                    case "deepseek-live": resultName = "qa-deepseek-live-results.json"; break;
                    case "library-live": resultName = "qa-library-live/results.json"; break;
                    case "library-live-poi": resultName = "qa-library-live/poi-results.json"; break;
                    case "library-figma-ui": resultName = "qa-library-figma-ui/results.json"; break;
                    case "library-figma-supplement": resultName = "qa-library-figma-supplement/results.json"; break;
                    case "library-import-recovery": resultName = "qa-library-import-recovery/results.json"; break;
                    case "capability-parity-draft-rework": resultName = "qa-capability-parity-draft-rework-results.json"; break;
                    case "dayroute-verified-capability": resultName = "qa-dayroute-verified-capability-results.json"; break;
                    case "theme-figma": resultName = "qa-theme-figma-results.json"; break;
                    case "media-figma": resultName = getTargetContext().getResources().getConfiguration().fontScale > 1.3f
                            ? "qa-media-figma-large/results.json" : "qa-media-figma/results.json"; break;
                    case "explore-rework-seed": resultName = "qa-explore-rework-seed-results.json"; break;
                    case "explore-rework-place": resultName = "qa-explore-rework-place-results.json"; break;
                    case "explore-rework-restore-seed": resultName = "qa-explore-rework-restore-seed-results.json"; break;
                    case "service-setup": resultName = "qa-service-setup-results.json"; break;
                    default: resultName = "native-results.json";
                }
                Files.write(new File(dir,resultName).toPath(),selected.toString(2).getBytes(StandardCharsets.UTF_8));
                Bundle b=new Bundle();b.putString("results",selected.toString());
                boolean all=true;for(int i=0;i<selected.length();i++)all &= selected.getJSONObject(i).getBoolean("passed");
                finish(all?0:1,b);return;
            }
            if ("preferences-reopen".equals(arguments.getString("phase"))) {
                results=WarmChecks.reopenPreferences(getTargetContext());
                Bundle b=new Bundle();b.putString("results",results.toString());
                boolean all=true;for(int i=0;i<results.length();i++)all &= results.getJSONObject(i).getBoolean("passed");
                finish(all?0:1,b);return;
            }
            if ("credentials-reopen".equals(arguments.getString("phase"))) {
                results=WarmCredentialChecks.reopen(getTargetContext());
                Bundle b=new Bundle();b.putString("results",results.toString());
                boolean all=true;for(int i=0;i<results.length();i++)all &= results.getJSONObject(i).getBoolean("passed");
                finish(all?0:1,b);return;
            }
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
            if (!"legacy".equals(arguments.getString("phase"))) {
                JSONArray warm = WarmChecks.run(getTargetContext());
                for(int i=0;i<warm.length();i++) results.put(warm.getJSONObject(i));
                JSONArray workspaceChecks = WarmWorkspaceChecks.run(getTargetContext());
                for(int i=0;i<workspaceChecks.length();i++) results.put(workspaceChecks.getJSONObject(i));
                JSONArray preferenceChecks = WarmPreferencesChecks.run(getTargetContext());
                for(int i=0;i<preferenceChecks.length();i++) results.put(preferenceChecks.getJSONObject(i));
                JSONArray credentialChecks = WarmCredentialChecks.run(getTargetContext());
                for(int i=0;i<credentialChecks.length();i++) results.put(credentialChecks.getJSONObject(i));
                JSONArray credentialSdkChecks = WarmCredentialSdkChecks.run(getTargetContext());
                for(int i=0;i<credentialSdkChecks.length();i++) results.put(credentialSdkChecks.getJSONObject(i));
                JSONArray deepseekChecks = WarmDeepSeekChecks.run();
                for(int i=0;i<deepseekChecks.length();i++) results.put(deepseekChecks.getJSONObject(i));
                JSONArray amapChecks = WarmAmapChecks.run();
                for(int i=0;i<amapChecks.length();i++) results.put(amapChecks.getJSONObject(i));
                for(java.util.Map.Entry<String,Boolean> item : WarmNavigationChecks.run().entrySet())
                    check(results,item.getKey(),item.getValue(),"pure protocol");
            }
            Files.write(new File(dir,"native-results.json").toPath(),results.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Bundle b=new Bundle();b.putString("results",results.toString());
            boolean passed=true;for(int i=0;i<results.length();i++)passed &= results.getJSONObject(i).getBoolean("passed");
            finish(passed?0:1,b);
        }catch(Exception error){throw new RuntimeException(error);}
    }
}
