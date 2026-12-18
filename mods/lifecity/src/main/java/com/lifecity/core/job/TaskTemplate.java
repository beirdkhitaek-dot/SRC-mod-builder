package com.lifecity.core.job;

/** @param target meaning depends on kind: block/item tag or id, minigame topic, or empty. */
public record TaskTemplate(TaskKind kind, String label, String target, int min, int max, int xp) {}
