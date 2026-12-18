package com.lifecity.core.sim;

import java.util.List;
import java.util.Random;
import java.util.Set;

/** Generates citizen names that are unique within a registry. */
public final class NameGen {
    private static final List<String> FIRST_F = List.of("Emma", "Olivia", "Sofia", "Mia", "Chloe", "Grace", "Nora", "Ivy", "Maya", "Zoe", "Lena", "Aisha", "Priya", "Yuki", "Elena", "Hannah", "Ruby", "Camila", "Isla", "Tara");
    private static final List<String> FIRST_M = List.of("Liam", "Noah", "Ethan", "Lucas", "Mason", "Owen", "Leo", "Ryan", "Isaac", "Theo", "Omar", "Arjun", "Kenji", "Mateo", "Jack", "Daniel", "Felix", "Hugo", "Sam", "Victor");
    private static final List<String> LAST = List.of("Smith", "Garcia", "Miller", "Brown", "Wilson", "Clark", "Lee", "Walker", "Young", "Allen", "King", "Wright", "Scott", "Green", "Baker", "Adams", "Nelson", "Hill", "Campbell", "Mitchell",
        "Patel", "Nguyen", "Kim", "Tanaka", "Rossi", "Silva", "Novak", "Haddad", "Okafor", "Lindqvist", "Moreau", "Fischer", "Cohen", "Reyes", "Khan");
    private NameGen() {}
    public static String generate(Random r, boolean female, Set<String> taken) {
        List<String> firsts = female ? FIRST_F : FIRST_M;
        for (int i = 0; i < 60; i++) {
            String n = firsts.get(r.nextInt(firsts.size())) + " " + LAST.get(r.nextInt(LAST.size()));
            if (!taken.contains(n)) return n;
        }
        String base = firsts.get(r.nextInt(firsts.size())) + " " + (char) ('A' + r.nextInt(26)) + ". " + LAST.get(r.nextInt(LAST.size()));
        int k = 2; String n = base;
        while (taken.contains(n)) n = base + " " + (k++);
        return n;
    }
}
