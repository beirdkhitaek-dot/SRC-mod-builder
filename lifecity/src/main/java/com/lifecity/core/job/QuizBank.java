package com.lifecity.core.job;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Question pools for interviews, exams and in-shift mini-games. Arithmetic questions are generated, the rest are authored. */
public final class QuizBank {
    private static final Map<String, List<Question>> POOLS = new HashMap<>();
    private static void q(String topic, String prompt, int correct, String... opts) { POOLS.computeIfAbsent(topic, k -> new ArrayList<>()).add(new Question(prompt, opts, correct)); }
    static {
        q("general", "A customer is angry about a late order. What do you do first?", 1, "Argue your side", "Listen and apologise", "Ignore them", "Call security");
        q("general", "You notice a safety hazard at work. What is right?", 0, "Report it and make it safe", "Leave it for the next shift", "Hope nobody notices", "Take a photo only");
        q("general", "Your shift starts at 08:00. When should you arrive?", 2, "08:05", "08:00 exactly", "A little before 08:00", "Whenever");
        q("general", "A colleague needs help and you are busy. You...", 3, "Say no and walk off", "Pretend not to hear", "Tell the boss they are lazy", "Say when you will be free");
        q("law", "You find an unattended bag at a station. First step?", 1, "Open it", "Keep people away and report it", "Take it home", "Kick it");
        q("law", "What is 'probable cause'?", 2, "A hunch", "A rumour", "Reasonable grounds based on facts", "A confession");
        q("law", "A suspect asks for a lawyer. You must...", 0, "Stop questioning until counsel is present", "Keep asking", "Ignore it", "Hand them a fine");
        q("law", "Evidence found at a scene should be...", 3, "Cleaned", "Kept in a pocket", "Thrown away", "Logged and bagged");
        q("medical", "Heavy bleeding from a limb. First action?", 0, "Apply firm direct pressure", "Give water", "Remove the object stuck in it", "Wait");
        q("medical", "A patient is unconscious but breathing. You place them...", 2, "On their back with head up", "Sitting", "In the recovery position", "Face down flat");
        q("medical", "Which is a sign of dehydration?", 1, "Sweet breath", "Dark urine and dry mouth", "Blue fingertips", "A loud voice");
        q("medical", "Before treating a wound you should...", 3, "Skip washing", "Use any cloth", "Add salt", "Wash your hands");
        q("office", "A report is due in 2 hours but you have 3 jobs. You...", 1, "Do them all badly", "Prioritise by deadline", "Do the easiest", "Go for lunch");
        q("office", "Which file name is best for a Q3 sales summary?", 2, "final.docx", "stuff2.docx", "2026-Q3-sales-summary.docx", "new new new.docx");
        q("office", "You are sent confidential data by mistake. You...", 0, "Tell the sender and delete it", "Forward it", "Print it", "Post it");
        q("tech", "Which loop runs forever?  while (true) { }", 2, "for (i<3)", "if (x)", "while (true)", "return;");
        q("tech", "int a = 7 / 2;  What is a in Java?", 1, "3.5", "3", "4", "2");
        q("tech", "A NullPointerException means you...", 3, "Divided by zero", "Ran out of memory", "Mistyped a name", "Used a reference that is null");
        q("tech", "Best way to avoid losing code?", 0, "Version control and backups", "Email it to yourself once", "Never close the editor", "Trust luck");
        q("teaching", "A student struggles with a topic. You...", 2, "Move on", "Tell them off", "Explain it another way", "Give them the answers");
        q("teaching", "Which is good feedback?", 1, "Bad work", "Specific praise and one next step", "Silence", "Compare to others");
        q("aviation", "Before take-off you must...", 3, "Ignore the checklist", "Check only fuel", "Check only weather", "Complete the full checklist");
        q("aviation", "Strong headwind means your ground speed is...", 0, "Lower", "Higher", "Unchanged", "Zero");
        q("industry", "A machine makes an odd noise. You...", 1, "Keep running", "Stop it and report", "Turn music up", "Hit it");
        q("industry", "Hi-vis clothing is worn so you are...", 2, "Cold", "Fashionable", "Seen", "Anonymous");
    }
    private QuizBank() {}

    public static Question arithmetic(Random r) {
        int a = 3 + r.nextInt(17), b = 2 + r.nextInt(9), c = r.nextInt(20);
        int ans = a * b + c;
        int[] opts = {ans, ans + 1 + r.nextInt(5), ans - 1 - r.nextInt(5), ans + 10};
        List<Integer> idx = new ArrayList<>(List.of(0, 1, 2, 3)); Collections.shuffle(idx, r);
        String[] shown = new String[4]; int correct = 0;
        for (int i = 0; i < 4; i++) { shown[i] = String.valueOf(opts[idx.get(i)]); if (idx.get(i) == 0) correct = i; }
        return new Question("Invoice check: " + a + " x " + b + " + " + c + " = ?", shown, correct);
    }

    /** Pick a question for a topic (mixes in a generated arithmetic question for office-like topics). */
    public static Question pick(String topic, Random r) {
        List<Question> pool = POOLS.get(topic);
        if ((pool == null || pool.isEmpty()) || (topic.equals("office") && r.nextInt(3) == 0)) {
            if (pool == null || pool.isEmpty()) pool = POOLS.get("general");
            if (topic.equals("office")) return arithmetic(r);
        }
        return pool.get(r.nextInt(pool.size()));
    }
    public static List<Question> interview(String topic, Random r, int n) {
        List<Question> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(pick(i == 0 ? "general" : topic, r));
        return out;
    }
    public static boolean hasTopic(String t) { return POOLS.containsKey(t); }
}
