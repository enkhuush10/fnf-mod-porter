package com.enkhuush.porter;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.*;
import org.json.*;

class Porter {
    private static final String[] NOTE_TYPES = {"", "Alt Animation", "Hey!", "Hurt Note", "GF Sing", "No Animation"};
    private final String key, model;
    private final Consumer<String> log;
    private final StringBuilder report = new StringBuilder("Porting report. Playtest everything.\n");
    private final Map<String, ZipEntry> files = new TreeMap<>();
    private final Set<String> written = new HashSet<>();
    private final Map<String, String[]> songChars = new HashMap<>();
    private ZipFile zip;
    private ZipOutputStream out;
    private String guides;

    Porter(String key, String model, Consumer<String> log) {
        this.key = key;
        this.model = model;
        this.log = log;
    }

    String run(File in, OutputStream os) throws Exception {
        try (ZipFile z = new ZipFile(in); ZipOutputStream o = new ZipOutputStream(os)) {
            zip = z;
            out = o;
            index();
            guides = resource("porting_guide.md") + "\n" + resource("lua_api.md");
            write("_polymod_meta.json", new JSONObject().put("title", "Ported mod")
                    .put("description", "Ported from Psych Engine").put("api_version", "0.8.0")
                    .put("mod_version", "1.0.0").put("license", "Keep the original mod's credits").toString(2));
            charts();
            for (String path : files.keySet()) {
                try {
                    route(path);
                } catch (Exception e) {
                    note(path + ": failed (" + e.getMessage() + ")");
                }
            }
            write("PORT_REPORT.txt", report.toString());
        }
        return report.toString();
    }

    /* Finds the mod root, so zips with a wrapper folder also work. */
    private void index() {
        List<? extends ZipEntry> all = Collections.list(zip.entries());
        String root = null;
        for (ZipEntry e : all) {
            String n = "/" + e.getName();
            for (String dir : new String[]{"/data/", "/characters/", "/songs/", "/weeks/", "/stages/", "/images/"}) {
                int i = n.indexOf(dir);
                if (i >= 0 && (root == null || i < root.length())) root = n.substring(1, i + 1);
            }
        }
        if (root == null) throw new IllegalArgumentException("No Psych mod folders found in this zip");
        for (ZipEntry e : all)
            if (!e.isDirectory() && e.getName().startsWith(root)) files.put(e.getName().substring(root.length()), e);
    }

    private void route(String p) throws Exception {
        String name = p.substring(p.lastIndexOf('/') + 1);
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".lua") || lower.endsWith(".hx")) script(p);
        else if (p.startsWith("characters/") && lower.endsWith(".json")) character(p, id(base(name)));
        else if (p.startsWith("stages/") && lower.endsWith(".json")) stage(p, stageId(base(name)));
        else if (p.startsWith("weeks/") && lower.endsWith(".json")) week(p, base(name));
        else if (p.startsWith("songs/") && lower.endsWith(".ogg")) audio(p, name);
        else if (p.startsWith("images/icons/") || p.startsWith("images/storymenu/")) copy(p, p);
        else if (p.startsWith("images/")) copy(p, "shared/" + p);
        else if (p.startsWith("sounds/") || p.startsWith("music/") || p.startsWith("videos/") || p.startsWith("fonts/")) copy(p, p);
        else if (!p.startsWith("data/")) note(p + ": not ported");
    }

    private void charts() throws Exception {
        Map<String, Map<String, String>> songs = new TreeMap<>();
        for (String p : files.keySet()) {
            String[] s = p.split("/");
            if (s.length != 3 || !s[0].equals("data") || !s[2].endsWith(".json") || s[2].equals("events.json")) continue;
            String file = base(s[2]).toLowerCase(Locale.ROOT), folder = s[1].toLowerCase(Locale.ROOT);
            if (!file.equals(folder) && !file.startsWith(folder + "-")) continue;
            String diff = file.equals(folder) ? "normal" : file.substring(folder.length() + 1);
            songs.computeIfAbsent(s[1], x -> new TreeMap<>()).put(diff, p);
        }
        for (Map.Entry<String, Map<String, String>> song : songs.entrySet()) {
            try {
                chart(song.getKey(), song.getValue());
            } catch (Exception e) {
                note("Song " + song.getKey() + ": failed (" + e.getMessage() + ")");
            }
        }
    }

    private void chart(String folder, Map<String, String> diffs) throws Exception {
        String song = id(folder);
        JSONObject notes = new JSONObject(), speeds = new JSONObject(), first = null;
        JSONArray events = new JSONArray(), times = new JSONArray();
        for (Map.Entry<String, String> d : diffs.entrySet()) {
            JSONObject c = songObject(d.getValue());
            boolean v1 = c.optString("format").startsWith("psych_v1");
            boolean main = first == null;
            if (main) first = c;
            double bpm = c.optDouble("bpm", 100), time = 0;
            if (main) times.put(new JSONObject().put("t", 0).put("bpm", bpm));
            int focus = -1;
            JSONArray list = new JSONArray(), sections = c.optJSONArray("notes");
            for (int i = 0; sections != null && i < sections.length(); i++) {
                JSONObject s = sections.getJSONObject(i);
                if (s.optBoolean("changeBPM") && s.optDouble("bpm", 0) > 0) {
                    bpm = s.getDouble("bpm");
                    if (main) times.put(new JSONObject().put("t", time).put("bpm", bpm));
                }
                boolean must = s.optBoolean("mustHitSection");
                int target = s.optBoolean("gfSection") ? 2 : must ? 0 : 1;
                if (main && target != focus) {
                    focus = target;
                    events.put(new JSONObject().put("t", time).put("e", "FocusCamera").put("v", new JSONObject().put("char", target)));
                }
                JSONArray sn = s.optJSONArray("sectionNotes");
                for (int j = 0; sn != null && j < sn.length(); j++) {
                    JSONArray n = sn.getJSONArray(j);
                    int data = n.getInt(1);
                    if (data < 0) {
                        if (main) event(song, events, n.getDouble(0), n.optString(2), n.optString(3), n.optString(4));
                        continue;
                    }
                    int lane = data % 8;
                    if (!v1) lane = data % 4 + ((must == (lane < 4)) ? 0 : 4);
                    JSONObject note = new JSONObject().put("t", n.getDouble(0)).put("d", lane).put("l", n.optDouble(2, 0));
                    Object raw = n.opt(3);
                    String kind = raw instanceof String ? (String) raw : "";
                    if (raw instanceof Number) {
                        int t = ((Number) raw).intValue();
                        if (t > 0 && t < NOTE_TYPES.length) kind = NOTE_TYPES[t];
                    }
                    if (!kind.isEmpty()) {
                        note.put("k", kind);
                        note(song + ": note type '" + kind + "' needs a NoteKind script");
                    }
                    list.put(note);
                }
                double beats = s.optDouble("sectionBeats", s.optInt("lengthInSteps", 16) / 4.0);
                time += beats * 60000 / bpm;
            }
            notes.put(d.getKey(), list);
            speeds.put(d.getKey(), c.optDouble("speed", 1));
            if (main) events(song, c.optJSONArray("events"), events);
        }
        String extra = "data/" + folder + "/events.json";
        if (files.containsKey(extra)) events(song, songObject(extra).optJSONArray("events"), events);
        String bf = id(first.optString("player1", "bf")), dad = id(first.optString("player2", "dad"));
        String gf = id(first.optString("gfVersion", first.optString("player3", "gf")));
        songChars.put(song, new String[]{bf, dad});
        JSONObject play = new JSONObject().put("songVariations", new JSONArray())
                .put("difficulties", new JSONArray(diffs.keySet()))
                .put("characters", new JSONObject().put("player", bf).put("opponent", dad).put("girlfriend", gf))
                .put("stage", stageId(first.optString("stage", "stage"))).put("noteStyle", "funkin");
        String dir = "data/songs/" + song + "/" + song;
        write(dir + "-metadata.json", new JSONObject().put("version", "2.2.4")
                .put("songName", first.optString("song", folder)).put("artist", "Unknown").put("timeFormat", "ms")
                .put("timeChanges", times).put("playData", play).put("generatedBy", "fnf-mod-porter").toString(2));
        write(dir + "-chart.json", new JSONObject().put("version", "2.0.0").put("scrollSpeed", speeds)
                .put("events", events).put("notes", notes).put("generatedBy", "fnf-mod-porter").toString());
        log.accept("Chart: " + song);
    }

    private JSONObject songObject(String p) throws Exception {
        JSONObject root = json(p);
        return root.optJSONObject("song") != null ? root.getJSONObject("song") : root;
    }

    private void events(String song, JSONArray in, JSONArray target) throws Exception {
        for (int i = 0; in != null && i < in.length(); i++) {
            JSONArray group = in.getJSONArray(i), items = group.getJSONArray(1);
            for (int j = 0; j < items.length(); j++) {
                JSONArray e = items.getJSONArray(j);
                event(song, target, group.getDouble(0), e.optString(0), e.optString(1), e.optString(2));
            }
        }
    }

    private void event(String song, JSONArray target, double t, String name, String a, String b) throws Exception {
        target.put(new JSONObject().put("t", t).put("e", name).put("v", new JSONObject().put("value1", a).put("value2", b)));
        note(song + ": event '" + name + "' needs a SongEvent script");
    }

    private void character(String p, String name) throws Exception {
        JSONObject c = json(p);
        String[] sheets = c.optString("image").split(",");
        String image = sheets[0].trim();
        String type = files.containsKey("images/" + image + "/Animation.json") ? "animateatlas"
                : files.containsKey("images/" + image + ".txt") ? "packer"
                : sheets.length > 1 ? "multisparrow" : "sparrow";
        if (!type.equals("sparrow")) note(name + ": check its spritesheet (" + type + ")");
        JSONArray anims = new JSONArray(), in = c.getJSONArray("animations");
        String start = "idle";
        for (int i = 0; i < in.length(); i++) {
            JSONObject a = in.getJSONObject(i);
            if (a.getString("anim").equals("danceLeft")) start = "danceLeft";
            String prefix = a.getString("name");
            JSONObject n = new JSONObject().put("name", a.getString("anim")).put("prefix", prefix)
                    .put("offsets", a.optJSONArray("offsets")).put("frameRate", a.optInt("fps", 24))
                    .put("looped", a.optBoolean("loop"));
            JSONArray ind = a.optJSONArray("indices");
            if (ind != null && ind.length() > 0) n.put("frameIndices", ind);
            if (type.equals("multisparrow")) {
                for (String sheet : sheets) {
                    String xml = "images/" + sheet.trim() + ".xml";
                    if (files.containsKey(xml) && text(xml).contains("name=\"" + prefix)) {
                        if (!sheet.trim().equals(image)) n.put("assetPath", sheet.trim());
                        break;
                    }
                }
            }
            anims.put(n);
        }
        write("data/characters/" + name + ".json", new JSONObject().put("version", "1.0.0").put("name", name)
                .put("renderType", type).put("assetPath", image).put("scale", c.optDouble("scale", 1))
                .put("healthIcon", new JSONObject().put("id", c.optString("healthicon", name)))
                .put("offsets", c.optJSONArray("position")).put("cameraOffsets", c.optJSONArray("camera_position"))
                .put("flipX", c.optBoolean("flip_x")).put("isPixel", c.optBoolean("no_antialiasing"))
                .put("singTime", c.optDouble("sing_duration", 4)).put("startingAnimation", start)
                .put("animations", anims).toString(2));
    }

    private void stage(String p, String name) throws Exception {
        JSONObject s = json(p), chars = new JSONObject();
        String[][] map = {{"bf", "boyfriend"}, {"gf", "girlfriend"}, {"dad", "opponent"}};
        int z = 100;
        for (String[] m : map) {
            JSONObject c = new JSONObject().put("zIndex", z += 100).put("cameraOffsets", new JSONArray().put(0).put(0));
            if (s.has(m[1])) c.put("position", s.getJSONArray(m[1]));
            chars.put(m[0], c);
        }
        JSONArray props = new JSONArray(), objects = s.optJSONArray("objects");
        for (int i = 0; objects != null && i < objects.length(); i++) {
            JSONObject o = objects.getJSONObject(i);
            String type = o.optString("type");
            int depth = (i + 1) * 10;
            String who = type.startsWith("boyfriend") ? "bf" : type.startsWith("gf") ? "gf" : type.startsWith("dad") ? "dad" : null;
            if (who != null) {
                chars.getJSONObject(who).put("zIndex", depth);
                continue;
            }
            boolean square = type.equals("square");
            JSONObject prop = new JSONObject().put("name", o.optString("name", "prop" + i)).put("zIndex", depth)
                    .put("assetPath", square ? "#" + o.optString("color", "FFFFFF").replace("#", "") : o.optString("image"))
                    .put("position", new JSONArray().put(o.optDouble("x", 0)).put(o.optDouble("y", 0)))
                    .put("scale", o.optJSONArray("scale")).put("scroll", o.optJSONArray("scroll"))
                    .put("alpha", o.optDouble("alpha", 1)).put("isPixel", !o.optBoolean("antialiasing", true))
                    .put("flipX", o.optBoolean("flipX"));
            JSONArray in = o.optJSONArray("animations");
            if (type.equals("animatedSprite") && in != null) {
                JSONArray anims = new JSONArray();
                for (int j = 0; j < in.length(); j++) {
                    JSONObject a = in.getJSONObject(j);
                    JSONObject n = new JSONObject().put("name", a.optString("anim")).put("prefix", a.optString("name"))
                            .put("frameRate", a.optInt("fps", 24)).put("looped", a.optBoolean("loop"))
                            .put("offsets", a.optJSONArray("offsets"));
                    JSONArray ind = a.optJSONArray("indices");
                    if (ind != null && ind.length() > 0) n.put("frameIndices", ind);
                    anims.put(n);
                }
                prop.put("animType", files.containsKey("images/" + o.optString("image") + ".txt") ? "packer" : "sparrow")
                        .put("animations", anims).put("startingAnimation", o.optString("firstAnimation"));
            }
            props.put(prop);
        }
        write("data/stages/" + name + ".json", new JSONObject().put("version", "1.0.1").put("name", name)
                .put("cameraZoom", s.optDouble("defaultZoom", 0.9)).put("directory", "shared")
                .put("props", props).put("characters", chars).toString(2));
        note(name + ": check character positions in the Stage Editor (" + props.length() + " props converted)");
    }

    private void week(String p, String name) throws Exception {
        JSONObject w = json(p);
        JSONArray songs = new JSONArray(), in = w.getJSONArray("songs");
        for (int i = 0; i < in.length(); i++) songs.put(id(in.getJSONArray(i).getString(0)));
        write("data/levels/" + id(name) + ".json", new JSONObject().put("version", "1.0.0")
                .put("name", w.optString("storyName", name)).put("titleAsset", "storymenu/" + name)
                .put("songs", songs).put("props", new JSONArray()).put("background", "#F9CF51")
                .put("visible", !w.optBoolean("hideStoryMode")).toString(2));
    }

    private void audio(String p, String name) throws Exception {
        String[] s = p.split("/");
        if (s.length != 3) {
            note(p + ": unexpected audio location");
            return;
        }
        String song = id(s[1]);
        String[] c = songChars.get(song);
        if (c != null && name.equalsIgnoreCase("Voices-Player.ogg")) name = "Voices-" + c[0] + ".ogg";
        if (c != null && name.equalsIgnoreCase("Voices-Opponent.ogg")) name = "Voices-" + c[1] + ".ogg";
        copy(p, "songs/" + song + "/" + name);
    }

    private void script(String p) throws Exception {
        copy(p, "_original_scripts/" + p);
        if (key.isEmpty()) {
            note(p + ": not ported (no API key)");
            return;
        }
        log.accept("Asking Gemini: " + p);
        String prompt = "Port this Psych Engine script to a Friday Night Funkin' V-Slice 0.8.x .hxc scripted class. "
                + "Follow the reference below. Reply with code only.\n\nREFERENCE:\n" + guides
                + "\n\nSCRIPT PATH: " + p + "\n\n" + text(p);
        try {
            String code = gemini(prompt).replaceAll("(?m)^```.*$", "").trim();
            write("scripts/" + base(p).replaceAll("[^A-Za-z0-9]", "_") + ".hxc", code + "\n");
            note(p + ": AI-ported, untested");
        } catch (Exception e) {
            note(p + ": Gemini failed (" + e.getMessage() + ")");
        }
    }

    private String gemini(String prompt) throws Exception {
        String body = new JSONObject().put("contents", new JSONArray().put(new JSONObject()
                .put("parts", new JSONArray().put(new JSONObject().put("text", prompt))))).toString();
        for (int attempt = 1; ; attempt++) {
            HttpURLConnection c = (HttpURLConnection) new URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent").openConnection();
            c.setConnectTimeout(30000);
            c.setReadTimeout(180000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("x-goog-api-key", key);
            try (OutputStream o = c.getOutputStream()) {
                o.write(body.getBytes(StandardCharsets.UTF_8));
            }
            int status = c.getResponseCode();
            if (status == 200) {
                JSONArray parts = new JSONObject(read(c.getInputStream())).getJSONArray("candidates")
                        .getJSONObject(0).getJSONObject("content").getJSONArray("parts");
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < parts.length(); i++) b.append(parts.getJSONObject(i).optString("text"));
                return b.toString();
            }
            if ((status != 429 && status != 503) || attempt == 4) throw new IOException("HTTP " + status);
            log.accept("Rate limited, waiting...");
            Thread.sleep(20000L * attempt);
        }
    }

    private String resource(String name) throws IOException {
        InputStream in = Porter.class.getClassLoader().getResourceAsStream("assets/" + name);
        if (in != null) return read(in);
        note("Guide " + name + " could not be loaded");
        return "";
    }

    private void note(String s) {
        if (report.indexOf("\n- " + s + "\n") < 0) report.append("- ").append(s).append("\n");
    }

    /* Same rule as Psych's Paths.formatToSongPath. */
    private static String id(String s) {
        return s.replaceAll("[~&;:<>#\\s]", "-").replaceAll("[.,'\"%?!]", "").trim().toLowerCase(Locale.ROOT);
    }

    private static String stageId(String s) {
        String v = id(s);
        return v.isEmpty() || v.equals("stage") ? "mainStage" : v;
    }

    private static String base(String s) {
        int dot = s.lastIndexOf('.');
        return dot < 0 ? s : s.substring(0, dot);
    }

    private static String read(InputStream in) throws IOException {
        try (InputStream i = in; ByteArrayOutputStream b = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            for (int n; (n = i.read(buf)) > 0; ) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private String text(String p) throws IOException {
        return read(zip.getInputStream(files.get(p))).replace("\uFEFF", "");
    }

    private JSONObject json(String p) throws Exception {
        return new JSONObject(text(p));
    }

    private void write(String path, String content) throws IOException {
        if (!written.add(path)) {
            note(path + ": name clash, second file skipped");
            return;
        }
        out.putNextEntry(new ZipEntry(path));
        out.write(content.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }

    private void copy(String from, String to) throws IOException {
        if (!written.add(to)) return;
        out.putNextEntry(new ZipEntry(to));
        try (InputStream in = zip.getInputStream(files.get(from))) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        }
        out.closeEntry();
    }
}
