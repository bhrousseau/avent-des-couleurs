package com.widedot.calendar.data;

/**
 * Représente une phrase dans un dialogue, avec optionnellement un nom de question associé
 */
public class PhraseEntry {
    private final String text;
    private final String questionName; // null si pas de question associée
    
    public PhraseEntry(String text, String questionName) {
        this.text = text;
        this.questionName = questionName;
    }
    
    public PhraseEntry(String text) {
        this(text, null);
    }
    
    public String getText() {
        return text;
    }
    
    public String getQuestionName() {
        return questionName;
    }
    
    public boolean hasQuestion() {
        return questionName != null && !questionName.isEmpty();
    }
}

