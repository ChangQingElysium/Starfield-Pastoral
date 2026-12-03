import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.stardew.craft.client.npcnative.NativeActorAnimation;
import com.stardew.craft.client.npcnative.NativeGeorgePose;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.npc.animation.SamActivity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;

/** Exercise scripted playback against shipped native resources, without a game client. */
public final class NativeActorAnimationChecks {
    public static void main(String[] args) throws Exception {
        var gson = new Gson();
        var models = new HashMap<String, NativeNpcModel>();
        try (var files = Files.list(Path.of(args[0]))) {
            for (var file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                models.put(file.getFileName().toString().replace(".json", ""),
                        gson.fromJson(Files.readString(file), NativeNpcModel.class));
            }
        }
        for (var entry : models.entrySet()) if (entry.getKey().startsWith("derby_angler_"))
            fishingContact(entry.getKey(), entry.getValue());
        System.out.println("PASS: trout derby two-hand rod contact at 120 Hz");
        int commands = 0;
        // Check actual cutscene aliases, including Willy fishing -> idle and Pam idle.
        try (var files = Files.list(Path.of(args[1]))) {
            for (var file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                var root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                var actors = new HashMap<String, String>();
                var outfits = new HashMap<String, String>();
                for (var value : root.getAsJsonArray("commands")) {
                    var command = value.getAsJsonObject();
                    String type = command.get("cmd").getAsString();
                    if (type.equals("spawn_actor")) {
                        String tag = command.get("actor").getAsString();
                        actors.put(tag, command.get("npc_id").getAsString());
                        outfits.remove(tag);
                    }
                    if (type.equals("set_actor_outfit")) {
                        String tag = command.get("actor").getAsString();
                        String outfit = command.get("outfit").getAsString();
                        if (outfit.isEmpty()) outfits.remove(tag);
                        else outfits.put(tag, actors.get(tag) + "_" + outfit);
                    }
                    if (!type.equals("animate")) continue;
                    String tag = command.get("actor").getAsString();
                    String id = actors.get(tag);
                    if ("$wedding_spouse".equals(id)) {
                        String request = command.get("anim").getAsString();
                        for (String spouse : List.of("abigail", "alex", "elliott", "emily", "haley", "harvey",
                                "leah", "maru", "penny", "sam", "sebastian", "shane")) {
                            var model = models.get(outfits.getOrDefault(tag, id).replace(id, spouse));
                            if (model == null) throw new AssertionError("Missing wedding outfit: " + spouse);
                            String clip = NativeActorAnimation.resolve(model, spouse, request);
                            if (clip == null) throw new AssertionError("Missing wedding clip: " + spouse + "/" + request);
                            var pose = new NativeNpcPose(model);
                            NativeActorAnimation.apply(pose, model, clip, .37, command.has("loop") && command.get("loop").getAsBoolean());
                            finite(pose);
                            commands++;
                        }
                        continue;
                    }
                    var model = models.get(outfits.getOrDefault(tag, id));
                    if (model == null && outfits.containsKey(tag))
                        throw new AssertionError("Missing cutscene outfit: " + outfits.get(tag));
                    if (model == null) continue; // Player actors and characters not yet migrated.
                    String request = command.get("anim").getAsString();
                    // Empty requests explicitly clear the event overlay and resume the normal pose.
                    if (request.isEmpty()) {
                        if (NativeActorAnimation.resolve(model, id, request) != null)
                            throw new AssertionError("Empty request resolved as a custom clip");
                        continue;
                    }
                    var activity = "sam".equals(id) ? SamActivity.fromAnimation(request) : null;
                    if (activity != null) model = models.get(activity.asset());
                    String clip = NativeActorAnimation.resolve(model, id,
                            activity != null ? activity.scriptClip(request) : request);
                    var pose = new NativeNpcPose(model);
                    if ("spouse_kiss".equals(request)) {
                        var wedding = models.get(id + "_wedding");
                        if (wedding == null) throw new AssertionError("Missing wedding pose model: " + id);
                        var kiss = wedding.clips().get("animation." + id + ".wedding_kiss");
                        if (kiss == null) throw new AssertionError("Missing wedding kiss: " + id);
                        pose.sampleCostumeClip(wedding, kiss, .5, 1);
                    } else if (id.equals("harvey") && request.equals("dinner_reach")) {
                        NativeActorAnimation.dinnerReach(pose, 8);
                    } else if (id.equals("george") && request.equals("leek_look")) {
                        NativeGeorgePose.gift(pose, request, 8);
                    } else {
                        if (clip == null) {
                            if (!(id.equals("willy") && request.equals("fishing")))
                                throw new AssertionError(file.getFileName() + ": unresolved cutscene clip " + id + "/" + request);
                            if (Files.exists(Path.of(args[2], "willy.animation.json")))
                                throw new AssertionError("Retired Willy animation is still packaged");
                            clip = NativeActorAnimation.resolve(model, id, "idle");
                        }
                        NativeActorAnimation.apply(pose, model, clip, .37, command.has("loop") && command.get("loop").getAsBoolean());
                    }
                    finite(pose);
                    commands++;
                }
            }
        }
        int clips = 0;
        for (var entry : models.entrySet()) {
            var model = entry.getValue();
            for (String name : model.clips().keySet()) {
                if (!name.equals(NativeActorAnimation.resolve(model, entry.getKey(), name)))
                    throw new AssertionError("Fully qualified clip lost: " + name);
                String prefix = "animation." + entry.getKey() + ".";
                if (name.startsWith(prefix) && !name.equals(NativeActorAnimation.resolve(model, entry.getKey(), name.substring(prefix.length()))))
                    throw new AssertionError("Short alias lost: " + name);
                clips++;
            }
        }
        for (var action : SamActivity.values()) {
            var model = models.get(action.asset());
            for (String clip : List.of(action.playClip(), action.holdClip())) {
                var pose = new NativeNpcPose(model);
                NativeActorAnimation.apply(pose, model, clip, 20.37, false);
                finite(pose);
            }
        }
        streetSkateContacts(models.get("sam_skateboard"));
        timing(models.get("willy"));
        if (commands == 0 || clips == 0) throw new AssertionError("No shipped actor animations checked");
        System.out.println("PASS: " + commands + " shipped NPC animate commands; " + clips
                + " native clip names/aliases; Sam activities, script loop overrides, finite joint surfaces.");
        System.out.println("Known content gap: Willy fishing is not authored; current native idle is retained.");
    }

    /** Both shoes stay attached through the bank and half turn, including between authored keys. */
    private static void streetSkateContacts(NativeNpcModel model) {
        var names = model.bones().stream().map(NativeNpcModel.Bone::name).toList();
        int board = names.indexOf("skateboard");
        var feet = List.of(names.indexOf("foot_left"), names.indexOf("foot_right"));
        var pose = new NativeNpcPose(model);
        var baseline = new org.joml.Vector3f[feet.size()];
        String clip = "animation.sam.skateboard_street";
        float worst = 0;
        for (int sample = 0; sample <= Math.ceil(model.clips().get(clip).length() * 120); sample++) {
            pose.reset();
            NativeActorAnimation.apply(pose, model, clip, sample / 120.0, false);
            var skeleton = pose.matrices();
            var intoBoard = new org.joml.Matrix4f(skeleton[board]).invert();
            for (int i = 0; i < feet.size(); i++) {
                int index = feet.get(i);
                var foot = new org.joml.Vector3f(model.bones().get(index).origin());
                foot.y -= 3.12F;
                foot.z -= .5F;
                skeleton[index].transformPosition(foot);
                intoBoard.transformPosition(foot);
                if (sample == 0) baseline[i] = foot;
                else worst = Math.max(worst, baseline[i].distance(foot));
            }
        }
        if (!(worst < .07F)) throw new AssertionError("Street trick shoe drift in deck coordinates: " + worst);
        System.out.println("PASS: street trick two-shoe contact at 120 Hz; maximum drift in model units " + worst);
    }

    /** A rod rotating from +179 to -179 in one frame passes a key-only check but leaves the support hand. */
    private static void fishingContact(String id, NativeNpcModel model) {
        var pose = new NativeNpcPose(model);
        var origins = new HashMap<String, org.joml.Vector3f>();
        for (var bone : model.bones()) origins.put(bone.name(), new org.joml.Vector3f(bone.origin()));
        // Compare the real hand corners with the outermost layer of the jacket, in torso space.
        // A correct socket alone cannot detect a fist disappearing into the chest.
        var hands = model.quads().stream().filter(q -> q.sourcePart().startsWith("hand_")).toList();
        float chestFront = model.quads().stream().filter(q -> List.of("coat_body","storm_flap","collar","welt_pocket").contains(q.sourcePart()))
                .flatMap(q -> java.util.Arrays.stream(q.vertices())).map(v -> v[2]).min(Float::compare).orElseThrow();
        if (hands.isEmpty()) throw new AssertionError(id + " has no hand geometry");
        float stature = origins.get("arm_right").x / 5.5F;
        float minClearance = Float.POSITIVE_INFINITY;
        for (var action : List.of("idle", "reel")) {
            var name = "animation." + id + "." + action;
            int samples = (int)Math.ceil(model.clips().get(name).length() * 120);
            for (int frame = 0; frame <= samples; frame++) {
                pose.reset();
                pose.apply(name, frame / 120.0);
                var matrices = pose.matrices();
                var intoChest = new org.joml.Matrix4f(pose.boneMatrix("body")).invert();
                for (var hand : hands) for (var v : hand.vertices()) {
                    var point = new org.joml.Vector3f(v[0],v[1],v[2]);
                    matrices[hand.bone()].transformPosition(point);
                    intoChest.transformPosition(point);
                    minClearance = Math.min(minClearance,chestFront-point.z);
                }
                for (var side : List.of("right","left")) {
                    boolean right=side.equals("right");
                    var socket=new org.joml.Vector3f(origins.get(right ? "grip" : "support"));
                    pose.boneMatrix("rod").transformPosition(socket);
                    new org.joml.Matrix4f(pose.boneMatrix("forearm_"+side)).invert().transformPosition(socket);
                    var palm=origins.get("forearm_"+side);
                    // The centre line of the 1.02-unit cork sits half its width outside the palm.
                    if (Math.abs(socket.x-palm.x-(right?-2.01F:2.01F)*stature) > .08F
                            || Math.abs(socket.y-palm.y+5*stature) > .10F || Math.abs(socket.z-palm.z) > .10F)
                        throw new AssertionError(id+" lost palm contact during "+action+" at "+frame+"/120s");
                }
            }
        }
        if (minClearance < .5F) throw new AssertionError(id+" hand-to-jacket clearance "+minClearance);
        System.out.printf("%s minimum hand-to-jacket clearance %.3f model units%n",id,minClearance);
    }

    private static void timing(NativeNpcModel source) {
        var keys = List.of(new NativeNpcModel.Key(0, new float[]{0,0,0}, new float[]{0,0,0}, false),
                new NativeNpcModel.Key(1, new float[]{10,0,0}, new float[]{10,0,0}, false));
        for (boolean authoredLoop : new boolean[]{false, true}) {
            var clip = new NativeNpcModel.Clip(1, authoredLoop,
                    List.of(new NativeNpcModel.Track(0, "position", keys)));
            var model = new NativeNpcModel(source.version(), source.texture(), source.bones(), source.quads(),
                    java.util.Map.of("script", clip), source.profile());
            for (boolean scriptLoop : new boolean[]{false, true}) {
                for (double elapsed : new double[]{-.5, .25, 1, 1.25, 9.25}) {
                    var pose = new NativeNpcPose(model);
                    NativeActorAnimation.apply(pose, model, "script", elapsed, scriptLoop);
                    double expected = (scriptLoop ? Math.max(0,elapsed) % 1 : Math.clamp(elapsed,0,1)) * 10;
                    if (Math.abs(pose.matrices()[0].m30() - expected) > 1e-5)
                        throw new AssertionError("Script once/loop timing at " + elapsed);
                }
            }
        }
    }

    private static void finite(NativeNpcPose pose) {
        var matrices = pose.matrices();
        for (var matrix : matrices) if (!matrix.isFinite()) throw new AssertionError("Invalid actor matrix");
        var surface = pose.surfaceVertices(matrices);
        if (surface != null) for (var quad : surface) if (quad != null)
            for (var vertex : quad) for (float coordinate : vertex)
                if (!Float.isFinite(coordinate)) throw new AssertionError("Invalid actor joint surface");
    }
}
