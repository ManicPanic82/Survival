package com.richard.survival.ui

enum class AppDestination(val label: String, val description: String) {
    HOME("Home", "Your survival dashboard"),
    EMERGENCY("Emergency", "Priority guidance for urgent situations"),
    ASSISTANT("AI Assistant", "Ask questions using your offline assistant"),
    KNOWLEDGE("Knowledge", "Browse the offline knowledge library"),
    FIRST_AID("First Aid", "Access reviewed first-aid information"),
    PREPAREDNESS("Preparedness", "Plans, contacts, supplies and checklists"),
    MAP_NAVIGATION("Map & Navigation", "Offline map and compass navigation"),
    CORPUS_SEARCH("Corpus Search", "Keyword and semantic search over the bundled corpus");

    companion object {
        /** Destinations shown in the bottom navigation bar (CORPUS_SEARCH is reached from Home). */
        val primary: List<AppDestination> = entries.filterNot { it == CORPUS_SEARCH }
    }
}
