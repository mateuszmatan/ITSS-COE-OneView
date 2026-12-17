package com.bbh.itss.coe.oneview.domain.agile;

import lombok.NoArgsConstructor;

import java.util.List;

import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public final class AgileReference {

    public static final List<MaturityLevel> LEVELS = List.of(
            new MaturityLevel(0, "NON-EXISTENT", "Non-existent",
                    "The team doesn't have agile-related knowledge or hasn't even started and needs training to "
                    + "align all team members. Recommendation: basic trainings to build understanding of agile "
                    + "process and practices and start applying them."),
            new MaturityLevel(1, "JUST STARTED / initial", "Just started",
                    "The team has a very basic level of agile practice adoption or is inconsistent in using "
                    + "agile practices. Team agile processes are not fully defined, but some practices exist. "
                    + "Recommendation: in-depth needs analysis and tailor-made trainings/mentoring regarding "
                    + "team's needs."),
            new MaturityLevel(2, "DEFINED / Agile process in place", "Defined",
                    "The team is applying well-defined agile processes and is consistently delivering value. "
                    + "The primary focus is to start measuring proper things and building a continuous "
                    + "improvement culture to increase maturity."),
            new MaturityLevel(3, "MATURING / Developing in agile manner", "Maturing",
                    "The team has a defined agile process, an established way of working to continuously "
                    + "deliver value and is measuring key indicators in order to work more effectively. The "
                    + "primary focus is on improving its maturity and quality of delivered value."),
            new MaturityLevel(4, "SEASONED / Agile applied", "Seasoned",
                    "The team is developing in an agile manner and releases frequently to satisfy customer "
                    + "needs: self-organized, adaptive planning, sustainable pace, continual improvement and "
                    + "automation. The primary focus is to keep this state."));

    public static final List<String> PILLARS = List.of("IT Shared Services", "Custody & Markets & AI Lab",
            "Fund Services & ETF", "Capital Partners Technology", "Corporate Technology", "Other");

    public static final List<String> RESPONDENT_ROLES = List.of("Business Analyst", "System Analyst",
            "Agile/Scrum Master", "Product Owner", "Product Manager", "Developer", "Tester", "Project Manager",
            "Delivery Manager", "People Manager", "Technical Lead", "Other");

    public static final List<SupportTopic> SUPPORT_TOPICS = List.of(
            new SupportTopic("Requirements gathering and refinement",
                    List.of("requirement", "refinement", "business logic", "business side", "uat", "gathering",
                            "stories")),
            new SupportTopic("Testing", List.of("test", "qa ")),
            new SupportTopic("Team building/integration",
                    List.of("team building", "integration", "cooperation", "contractor", "consultant")),
            new SupportTopic("Knowledge sharing (product)",
                    List.of("knowledge", "functionality", "explain", "understanding")),
            new SupportTopic("Agile knowledge", List.of("agile", "scrum", "learn")),
            new SupportTopic("Product ownership & planning",
                    List.of("product owner", "ownership", "prioriti", "planning", "vision", "roadmap", "management")),
            new SupportTopic("Data quality / environment", List.of("data", "environment", " env", "vdi")));

    public static MaturityLevel level(int level) {
        return LEVELS.get(level);
    }
}
