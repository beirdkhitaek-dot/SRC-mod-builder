package com.lifecity.core.job;

/** A multiple-choice question; the correct index never leaves the server. */
public record Question(String prompt, String[] options, int correct) {
    public boolean isCorrect(int pick) { return pick == correct; }
}
