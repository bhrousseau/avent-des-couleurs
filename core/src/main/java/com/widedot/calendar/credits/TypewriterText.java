package com.widedot.calendar.credits;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;

/**
 * Gère l'affichage typewriter caractère par caractère avec support des segments colorés
 */
public class TypewriterText {
    private final Array<CreditsTextData.TextSegment> segments;
    private final float speed; // Caractères par seconde
    private float currentTime;
    private int currentCharIndex; // Index du caractère actuel dans le texte complet
    private String fullText;
    private Array<CharInfo> charInfos; // Informations pour chaque caractère (position, couleur)
    
    private static class CharInfo {
        final char character;
        final Color color;
        final int segmentIndex;
        
        CharInfo(char character, Color color, int segmentIndex) {
            this.character = character;
            this.color = color;
            this.segmentIndex = segmentIndex;
        }
    }
    
    public TypewriterText(Array<CreditsTextData.TextSegment> segments, float speed) {
        this.segments = segments;
        this.speed = speed;
        this.currentTime = 0.0f;
        this.currentCharIndex = 0;
        
        // Construire le texte complet et les infos de caractères
        buildCharInfos();
    }
    
    private void buildCharInfos() {
        StringBuilder sb = new StringBuilder();
        charInfos = new Array<>();
        
        for (int segIdx = 0; segIdx < segments.size; segIdx++) {
            CreditsTextData.TextSegment seg = segments.get(segIdx);
            String text = seg.text;
            Color color = seg.color;
            
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                sb.append(c);
                charInfos.add(new CharInfo(c, color, segIdx));
            }
        }
        
        fullText = sb.toString();
    }
    
    /**
     * Met à jour le typewriter
     * @param delta Temps écoulé
     */
    public void update(float delta) {
        currentTime += delta;
        int targetChars = (int)(currentTime * speed);
        currentCharIndex = Math.min(targetChars, fullText.length());
    }
    
    /**
     * Obtient le texte actuellement visible
     */
    public String getVisibleText() {
        return fullText.substring(0, currentCharIndex);
    }
    
    /**
     * Obtient la couleur pour un caractère à l'index donné
     */
    public Color getColorForChar(int charIndex) {
        if (charIndex < 0 || charIndex >= charInfos.size) {
            return Color.WHITE;
        }
        return charInfos.get(charIndex).color;
    }
    
    /**
     * Vérifie si le typewriter est terminé
     */
    public boolean isComplete() {
        return currentCharIndex >= fullText.length();
    }
    
    /**
     * Réinitialise le typewriter
     */
    public void reset() {
        currentTime = 0.0f;
        currentCharIndex = 0;
    }
    
    /**
     * Obtient le texte complet (pour calculer la largeur)
     */
    public String getFullText() {
        return fullText;
    }
}

