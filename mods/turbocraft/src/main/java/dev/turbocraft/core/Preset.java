package dev.turbocraft.core;

public enum Preset {
	POTATO("Potato"),
	BALANCED("Balanced"),
	QUALITY("Quality");

	public final String label;

	Preset(String label) {
		this.label = label;
	}
}
