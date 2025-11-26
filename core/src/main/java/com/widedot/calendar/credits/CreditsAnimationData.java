package com.widedot.calendar.credits;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.JsonValue;

/**
 * Données pour un élément animation (atlas)
 */
public class CreditsAnimationData {
    private final String atlasPath;
    private final String animationName;
    private final Float scaleX; // null si non défini
    private final Float scaleY; // null si non défini
    private final CreditsImageData.Anchor anchor;
    private final boolean loop;
    private final boolean reverse;
    
    private CreditsAnimationData(String atlasPath, String animationName, Float scaleX, Float scaleY,
                                CreditsImageData.Anchor anchor, boolean loop, boolean reverse) {
        this.atlasPath = atlasPath;
        this.animationName = animationName;
        this.scaleX = scaleX;
        this.scaleY = scaleY;
        this.anchor = anchor;
        this.loop = loop;
        this.reverse = reverse;
    }
    
    public static CreditsAnimationData parse(JsonValue json) {
        String atlasPath = json.getString("atlas", null);
        if (atlasPath == null) {
            Gdx.app.error("CreditsAnimationData", "Chemin d'atlas manquant");
            return null;
        }
        
        String animationName = json.getString("animationName", null);
        if (animationName == null) {
            Gdx.app.error("CreditsAnimationData", "Nom d'animation manquant");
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
        
        // Rétrocompatibilité : si ni scaleX ni scaleY, utiliser width/height (comme scaleY)
        if (scaleX == null && scaleY == null) {
            if (json.has("width") && json.has("height")) {
                // Ancien système : on ne peut pas vraiment convertir, utiliser une valeur par défaut
                Gdx.app.log("CreditsAnimationData", "Utilisation de width/height dépréciée, utiliser scaleX ou scaleY");
            }
        }
        
        String anchorStr = json.getString("anchor", "center");
        CreditsImageData.Anchor anchor;
        try {
            anchor = CreditsImageData.Anchor.valueOf(anchorStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            Gdx.app.error("CreditsAnimationData", "Ancre invalide: " + anchorStr + ", utilisation de CENTER");
            anchor = CreditsImageData.Anchor.CENTER;
        }
        
        boolean loop = json.getBoolean("loop", true);
        boolean reverse = json.getBoolean("reverse", false);
        
        return new CreditsAnimationData(atlasPath, animationName, scaleX, scaleY, anchor, loop, reverse);
    }
    
    public String getAtlasPath() {
        return atlasPath;
    }
    
    public String getAnimationName() {
        return animationName;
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
    public float getWidth() {
        return 200.0f; // Valeur par défaut pour rétrocompatibilité
    }
    
    /**
     * @deprecated Utiliser getScaleX() ou getScaleY() à la place
     */
    @Deprecated
    public float getHeight() {
        return 200.0f; // Valeur par défaut pour rétrocompatibilité
    }
    
    public CreditsImageData.Anchor getAnchor() {
        return anchor;
    }
    
    public boolean isLoop() {
        return loop;
    }
    
    public boolean isReverse() {
        return reverse;
    }
}

