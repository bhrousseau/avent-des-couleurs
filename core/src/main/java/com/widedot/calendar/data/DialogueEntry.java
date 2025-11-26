package com.widedot.calendar.data;

import com.badlogic.gdx.utils.Array;

/**
 * Représente une entrée de dialogue dans une séquence
 */
public class DialogueEntry {
    private final String character;
    private final String position; // "left" ou "right"
    private final Array<PhraseEntry> phrases;
    private final AnimationConfig animations; // Optionnel, peut hériter de la séquence
    private final float scale; // scaleY : Hauteur relative au viewport (1.0 = hauteur du viewport, comme les crédits)
    
    public DialogueEntry(String character, String position, Array<PhraseEntry> phrases, AnimationConfig animations) {
        this(character, position, phrases, animations, 1.0f);
    }
    
    public DialogueEntry(String character, String position, Array<PhraseEntry> phrases, AnimationConfig animations, float scale) {
        this.character = character;
        this.position = position;
        this.phrases = phrases;
        this.animations = animations;
        this.scale = scale; // scaleY : hauteur relative au viewport
    }
    
    public String getCharacter() {
        return character;
    }
    
    public String getPosition() {
        return position;
    }
    
    public Array<PhraseEntry> getPhrases() {
        return phrases;
    }
    
    /**
     * Obtient le texte d'une phrase à l'index donné (compatibilité)
     */
    public String getPhraseText(int index) {
        if (index >= 0 && index < phrases.size) {
            return phrases.get(index).getText();
        }
        return null;
    }
    
    /**
     * Obtient le nom de question d'une phrase à l'index donné, ou null si pas de question
     */
    public String getQuestionName(int index) {
        if (index >= 0 && index < phrases.size) {
            return phrases.get(index).getQuestionName();
        }
        return null;
    }
    
    /**
     * Vérifie si une phrase à l'index donné a une question associée
     */
    public boolean hasQuestion(int index) {
        if (index >= 0 && index < phrases.size) {
            return phrases.get(index).hasQuestion();
        }
        return false;
    }
    
    public AnimationConfig getAnimations() {
        return animations;
    }
    
    /**
     * Obtient le scaleY (hauteur relative au viewport)
     * 1.0 = hauteur du viewport, comme dans les crédits
     */
    public float getScale() {
        return scale;
    }
    
    public boolean isLeft() {
        return "left".equalsIgnoreCase(position);
    }
    
    public boolean isRight() {
        return "right".equalsIgnoreCase(position);
    }
}

