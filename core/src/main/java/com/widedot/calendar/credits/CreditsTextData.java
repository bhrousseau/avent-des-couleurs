package com.widedot.calendar.credits;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonValue;

/**
 * Données pour un élément texte
 */
public class CreditsTextData {
    public enum Align {
        LEFT,
        CENTER,
        RIGHT
    }
    
    public static class TextSegment {
        public final String text;
        public final Color color;
        
        public TextSegment(String text, Color color) {
            this.text = text;
            this.color = color;
        }
    }
    
    private final float scale;
    private final Color defaultColor;
    private final String simpleText; // Texte simple (si pas de segments)
    private final Array<TextSegment> segments; // null si texte simple
    private final boolean typewriter;
    private final float typewriterSpeed;
    private final Align align;
    
    private CreditsTextData(float scale, Color defaultColor, String simpleText,
                           Array<TextSegment> segments, boolean typewriter, float typewriterSpeed, Align align) {
        this.scale = scale;
        this.defaultColor = defaultColor;
        this.simpleText = simpleText;
        this.segments = segments;
        this.typewriter = typewriter;
        this.typewriterSpeed = typewriterSpeed;
        this.align = align;
    }
    
    public static CreditsTextData parse(JsonValue json) {
        float scale = json.getFloat("scale", 1.0f);
        
        // Couleur par défaut
        Color defaultColor = Color.WHITE;
        JsonValue colorJson = json.get("color");
        if (colorJson != null && colorJson.isArray()) {
            defaultColor = new Color(
                colorJson.get(0).asFloat(),
                colorJson.get(1).asFloat(),
                colorJson.get(2).asFloat(),
                colorJson.size() > 3 ? colorJson.get(3).asFloat() : 1.0f
            );
        }
        
        // Segments ou texte simple
        String simpleText = null;
        Array<TextSegment> segments = null;
        JsonValue segmentsJson = json.get("segments");
        if (segmentsJson != null && segmentsJson.isArray()) {
            segments = new Array<>();
            for (JsonValue segJson = segmentsJson.child; segJson != null; segJson = segJson.next) {
                String text = segJson.getString("text", "");
                Color color = defaultColor;
                JsonValue segColorJson = segJson.get("color");
                if (segColorJson != null && segColorJson.isArray()) {
                    color = new Color(
                        segColorJson.get(0).asFloat(),
                        segColorJson.get(1).asFloat(),
                        segColorJson.get(2).asFloat(),
                        segColorJson.size() > 3 ? segColorJson.get(3).asFloat() : 1.0f
                    );
                }
                segments.add(new TextSegment(text, color));
            }
        } else {
            // Texte simple
            simpleText = json.getString("text", "");
        }
        
        boolean typewriter = json.getBoolean("typewriter", false);
        float typewriterSpeed = json.getFloat("typewriterSpeed", 50.0f);
        
        // Justification (left par défaut)
        Align align = Align.LEFT;
        String alignStr = json.getString("align", "left");
        try {
            align = Align.valueOf(alignStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            Gdx.app.error("CreditsTextData", "Justification invalide: " + alignStr + ", utilisation de LEFT");
            align = Align.LEFT;
        }
        
        return new CreditsTextData(scale, defaultColor, simpleText, segments, typewriter, typewriterSpeed, align);
    }
    
    public float getScale() {
        return scale;
    }
    
    public Color getDefaultColor() {
        return defaultColor;
    }
    
    public Array<TextSegment> getSegments() {
        return segments;
    }
    
    public boolean hasSegments() {
        return segments != null;
    }
    
    public boolean isTypewriter() {
        return typewriter;
    }
    
    public float getTypewriterSpeed() {
        return typewriterSpeed;
    }
    
    public String getSimpleText() {
        return simpleText;
    }
    
    /**
     * Obtient le texte complet (pour texte simple ou segments combinés)
     */
    public String getFullText() {
        if (segments != null) {
            StringBuilder sb = new StringBuilder();
            for (TextSegment seg : segments) {
                sb.append(seg.text);
            }
            return sb.toString();
        }
        return simpleText;
    }
    
    public Align getAlign() {
        return align;
    }
}

