package com.lifecity.core.job;

/** What the hiring logic needs to know about an applicant. */
public interface Qualifier {
    int reputation();
    Education education();
    boolean hasLicense(License l);
    int skillLevel(Skill s);
}
