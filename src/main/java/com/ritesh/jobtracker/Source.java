package com.ritesh.jobtracker;

public enum Source {
    LINKEDIN,
    INDEED,
    NAUKRI,
    FOUNDIT,
    SHINE,
    INTERNSHALA,
    UNSTOP,
    GLASSDOOR,
    WELLFOUND,
    CUTSHORT,
    INSTAHYRE,
    WORKDAY,
    SMARTRECRUITERS,
    GREENHOUSE,
    LEVER,
    ICIMS,
    TALEO,
    SUCCESSFACTORS,
    JOBVITE,
    ASHBY,
    SENT,
    MANUAL,
    COMPANY,
    DIRECT,
    OTHER;

    public static Source from(EmailRecord email) {
        return SourceDetector.detect(email.senderEmail(), email.ownEmail());
    }

}
