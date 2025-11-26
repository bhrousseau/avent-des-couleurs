package com.widedot.calendar.credits;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonValue;

/**
 * Représente un élément du générique (texte, image ou animation)
 */
public class CreditsElement {
    public enum Type {
        TEXT,
        IMAGE,
        ANIMATION
    }
    
    private final Type type;
    private final float offset; // Offset depuis la fin de l'élément précédent (ou relatif au groupe si groupId présent)
    private final float duration; // Durée totale de l'élément (override par groupDuration si groupId présent)
    private final float startTime; // Temps de début calculé
    private final float x;
    private final float y;
    private final float fadeIn;
    private final float fadeOut;
    
    // Groupes
    private final String groupId; // ID du groupe (null si pas de groupe)
    private final Float groupDuration; // Durée du groupe (null si pas de groupe)
    
    // Données spécifiques au type
    private final CreditsTextData textData;
    private final CreditsImageData imageData;
    private final CreditsAnimationData animationData;
    
    private CreditsElement(Type type, float offset, float duration, float startTime,
                          float x, float y, float fadeIn, float fadeOut,
                          String groupId, Float groupDuration,
                          CreditsTextData textData, CreditsImageData imageData, CreditsAnimationData animationData) {
        this.type = type;
        this.offset = offset;
        this.duration = duration;
        this.startTime = startTime;
        this.x = x;
        this.y = y;
        this.fadeIn = fadeIn;
        this.fadeOut = fadeOut;
        this.groupId = groupId;
        this.groupDuration = groupDuration;
        this.textData = textData;
        this.imageData = imageData;
        this.animationData = animationData;
    }
    
    /**
     * Parse un élément depuis JSON
     * @param json Le JSON de l'élément
     * @param previousEndTime Temps de fin de l'élément précédent (pour calcul du startTime si pas de groupe)
     * @param groupStartTime Temps de début du groupe (si groupId présent, sinon ignoré)
     * @param groupDuration Durée du groupe (si groupId présent, sinon ignoré)
     * @return L'élément parsé ou null en cas d'erreur
     */
    public static CreditsElement parse(JsonValue json, float previousEndTime, float groupStartTime, Float groupDuration) {
        String typeStr = json.getString("type", "");
        Type type;
        try {
            type = Type.valueOf(typeStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            Gdx.app.error("CreditsElement", "Type d'élément invalide: " + typeStr);
            return null;
        }
        
        // Lire groupId
        String groupId = json.getString("groupId", null);
        
        float offset = json.getFloat("offset", 0.0f);
        float duration = json.getFloat("duration", 1.0f);
        
        // Calculer startTime : relatif au groupe si groupId présent, sinon relatif au précédent
        float startTime;
        Float finalGroupDuration = null;
        if (groupId != null && !groupId.isEmpty()) {
            if (groupDuration == null) {
                Gdx.app.error("CreditsElement", "groupId présent mais groupDuration non fourni");
                return null;
            }
            // Offset relatif au début du groupe
            startTime = groupStartTime + offset;
            // Duration = groupDuration - offset (pour que chaque élément reste visible jusqu'à la fin du groupe)
            duration = groupDuration - offset;
            finalGroupDuration = groupDuration;
        } else {
            // Comportement classique : offset relatif à la fin du précédent
            startTime = previousEndTime + offset;
        }
        
        float x = json.getFloat("x", 0.0f);
        float y = json.getFloat("y", 0.0f);
        float fadeIn = json.getFloat("fadeIn", 0.5f);
        float fadeOut = json.getFloat("fadeOut", 0.5f);
        
        CreditsTextData textData = null;
        CreditsImageData imageData = null;
        CreditsAnimationData animationData = null;
        
        switch (type) {
            case TEXT:
                textData = CreditsTextData.parse(json);
                if (textData == null) {
                    return null;
                }
                break;
            case IMAGE:
                imageData = CreditsImageData.parse(json);
                if (imageData == null) {
                    return null;
                }
                break;
            case ANIMATION:
                animationData = CreditsAnimationData.parse(json);
                if (animationData == null) {
                    return null;
                }
                break;
        }
        
        return new CreditsElement(type, offset, duration, startTime, x, y, fadeIn, fadeOut,
                                 groupId, finalGroupDuration, textData, imageData, animationData);
    }
    
    public Type getType() {
        return type;
    }
    
    public float getOffset() {
        return offset;
    }
    
    public float getDuration() {
        return duration;
    }
    
    public float getStartTime() {
        return startTime;
    }
    
    public float getX() {
        return x;
    }
    
    public float getY() {
        return y;
    }
    
    public float getFadeIn() {
        return fadeIn;
    }
    
    public float getFadeOut() {
        return fadeOut;
    }
    
    public CreditsTextData getTextData() {
        return textData;
    }
    
    public CreditsImageData getImageData() {
        return imageData;
    }
    
    public CreditsAnimationData getAnimationData() {
        return animationData;
    }
    
    public String getGroupId() {
        return groupId;
    }
    
    public Float getGroupDuration() {
        return groupDuration;
    }
}

