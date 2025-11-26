package com.widedot.calendar.credits;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonValue;

/**
 * Données pour un élément image
 */
public class CreditsImageData {
    public enum Anchor {
        CENTER,
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_RIGHT,
        TOP,
        BOTTOM,
        LEFT,
        RIGHT
    }
    
    private final String path;
    private final Float scaleX; // null si non défini
    private final Float scaleY; // null si non défini
    private final Anchor anchor;
    
    private CreditsImageData(String path, Float scaleX, Float scaleY, Anchor anchor) {
        this.path = path;
        this.scaleX = scaleX;
        this.scaleY = scaleY;
        this.anchor = anchor;
    }
    
    public static CreditsImageData parse(JsonValue json) {
        String path = json.getString("path", null);
        if (path == null) {
            Gdx.app.error("CreditsImageData", "Chemin d'image manquant");
            return null;
        }
        
        // Support scaleX et scaleY (priorité à scaleX si les deux sont présents)
        Float scaleX = null;
        Float scaleY = null;
        
        if (json.has("scaleX")) {
            scaleX = json.getFloat("scaleX");
        }
        if (json.has("scaleY")) {
            scaleY = json.getFloat("scaleY");
        }
        
        // Rétrocompatibilité : si ni scaleX ni scaleY, utiliser scale (comme scaleY)
        if (scaleX == null && scaleY == null) {
            if (json.has("scale")) {
                scaleY = json.getFloat("scale");
            }
        }
        
        String anchorStr = json.getString("anchor", "center");
        Anchor anchor;
        try {
            anchor = Anchor.valueOf(anchorStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            Gdx.app.error("CreditsImageData", "Ancre invalide: " + anchorStr + ", utilisation de CENTER");
            anchor = Anchor.CENTER;
        }
        
        return new CreditsImageData(path, scaleX, scaleY, anchor);
    }
    
    public String getPath() {
        return path;
    }
    
    public Float getScaleX() {
        return scaleX;
    }
    
    public Float getScaleY() {
        return scaleY;
    }
    
    /**
     * @deprecated Utiliser getScaleX() ou getScaleY() à la place
     */
    @Deprecated
    public float getScale() {
        return scaleY != null ? scaleY : (scaleX != null ? scaleX : 1.0f);
    }
    
    public Anchor getAnchor() {
        return anchor;
    }
    
    /**
     * Calcule la position X réelle selon l'ancre
     */
    public float getActualX(float baseX, float imageWidth) {
        return getActualX(baseX, imageWidth, anchor);
    }
    
    /**
     * Calcule la position Y réelle selon l'ancre
     */
    public float getActualY(float baseY, float imageHeight) {
        return getActualY(baseY, imageHeight, anchor);
    }
    
    /**
     * Calcule la position X réelle selon l'ancre (méthode statique)
     */
    public static float getActualX(float baseX, float imageWidth, Anchor anchor) {
        switch (anchor) {
            case CENTER:
            case TOP:
            case BOTTOM:
                return baseX - imageWidth / 2.0f;
            case TOP_RIGHT:
            case RIGHT:
            case BOTTOM_RIGHT:
                return baseX - imageWidth;
            default: // TOP_LEFT, LEFT, BOTTOM_LEFT
                return baseX;
        }
    }
    
    /**
     * Calcule la position Y réelle selon l'ancre (méthode statique)
     */
    public static float getActualY(float baseY, float imageHeight, Anchor anchor) {
        switch (anchor) {
            case CENTER:
            case LEFT:
            case RIGHT:
                return baseY - imageHeight / 2.0f;
            case TOP:
            case TOP_LEFT:
            case TOP_RIGHT:
                return baseY - imageHeight;
            default: // BOTTOM, BOTTOM_LEFT, BOTTOM_RIGHT
                return baseY;
        }
    }
}

