package com.valeerp.search;

public record SearchResult(SearchType type, Long id, String title, String subtitle, String link) {
}
