package com.widedot.calendar.data;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonValue;

/**
 * Configuration d'animation pour un dialogue
 * Supporte la syntaxe mixte : string simple ou objet avec paramètres
 */
public class AnimationConfig {
    private final String startAnimation;
    private final boolean startLoop;
    private final Array<String> loopAnimations;
    private final Array<Boolean> loopAnimationLoops;
    private final String endAnimation;
    private final boolean endReverse;
    private final int endStartFrame;
    
    private AnimationConfig(String startAnimation, boolean startLoop,
                           Array<String> loopAnimations, Array<Boolean> loopAnimationLoops,
                           String endAnimation, boolean endReverse, int endStartFrame) {
        this.startAnimation = startAnimation;
        this.startLoop = startLoop;
        this.loopAnimations = loopAnimations;
        this.loopAnimationLoops = loopAnimationLoops;
        this.endAnimation = endAnimation;
        this.endReverse = endReverse;
        this.endStartFrame = endStartFrame;
    }
    
    /**
     * Parse une configuration d'animation depuis JSON
     * Supporte la syntaxe mixte : string ou objet
     */
    public static AnimationConfig parse(JsonValue animationsJson) {
        if (animationsJson == null) {
            return null;
        }
        
        // Parser start
        String startAnimation = null;
        boolean startLoop = false;
        JsonValue startJson = animationsJson.get("start");
        if (startJson != null) {
            if (startJson.isString()) {
                startAnimation = startJson.asString();
                startLoop = false; // Par défaut, start ne loop pas
            } else if (startJson.isObject()) {
                startAnimation = startJson.getString("name", null);
                startLoop = startJson.getBoolean("loop", false);
            }
        }
        
        // Parser loop
        Array<String> loopAnimations = new Array<>();
        Array<Boolean> loopAnimationLoops = new Array<>();
        JsonValue loopJson = animationsJson.get("loop");
        if (loopJson != null) {
            if (loopJson.isString()) {
                // Une seule animation en boucle
                loopAnimations.add(loopJson.asString());
                loopAnimationLoops.add(true);
            } else if (loopJson.isArray()) {
                // Array d'animations
                for (JsonValue loopItem = loopJson.child; loopItem != null; loopItem = loopItem.next) {
                    if (loopItem.isString()) {
                        loopAnimations.add(loopItem.asString());
                        loopAnimationLoops.add(true);
                    } else if (loopItem.isObject()) {
                        String name = loopItem.getString("name", null);
                        if (name != null) {
                            loopAnimations.add(name);
                            loopAnimationLoops.add(loopItem.getBoolean("loop", true));
                        }
                    }
                }
            }
        }
        
        // Parser end
        String endAnimation = null;
        boolean endReverse = false;
        int endStartFrame = 0;
        JsonValue endJson = animationsJson.get("end");
        if (endJson != null) {
            if (endJson.isString()) {
                endAnimation = endJson.asString();
                endReverse = false;
                endStartFrame = 0;
            } else if (endJson.isObject()) {
                endAnimation = endJson.getString("name", null);
                endReverse = endJson.getBoolean("reverse", false);
                endStartFrame = endJson.getInt("startFrame", 0);
            }
        }
        
        if (startAnimation == null && loopAnimations.size == 0 && endAnimation == null) {
            return null;
        }
        
        return new AnimationConfig(startAnimation, startLoop, loopAnimations, loopAnimationLoops,
                                 endAnimation, endReverse, endStartFrame);
    }
    
    /**
     * Crée une AnimationConfig avec tous les paramètres
     * Méthode factory pour créer des configurations programmatiquement
     */
    public static AnimationConfig create(String startAnimation, boolean startLoop,
                                         Array<String> loopAnimations, Array<Boolean> loopAnimationLoops,
                                         String endAnimation, boolean endReverse, int endStartFrame) {
        return new AnimationConfig(startAnimation, startLoop, loopAnimations, loopAnimationLoops,
                                 endAnimation, endReverse, endStartFrame);
    }
    
    /**
     * Fusionne deux configurations d'animation
     * Les valeurs de 'override' remplacent celles de 'base' si présentes
     */
    public static AnimationConfig merge(AnimationConfig base, AnimationConfig override) {
        if (base == null && override == null) {
            return null;
        }
        if (base == null) {
            return override;
        }
        if (override == null) {
            return base;
        }
        
        String startAnimation = override.startAnimation != null ? override.startAnimation : base.startAnimation;
        boolean startLoop = override.startAnimation != null ? override.startLoop : base.startLoop;
        
        Array<String> loopAnimations = override.loopAnimations.size > 0 ? override.loopAnimations : base.loopAnimations;
        Array<Boolean> loopAnimationLoops = override.loopAnimations.size > 0 ? override.loopAnimationLoops : base.loopAnimationLoops;
        
        String endAnimation = override.endAnimation != null ? override.endAnimation : base.endAnimation;
        boolean endReverse = override.endAnimation != null ? override.endReverse : base.endReverse;
        int endStartFrame = override.endAnimation != null ? override.endStartFrame : base.endStartFrame;
        
        return new AnimationConfig(startAnimation, startLoop, loopAnimations, loopAnimationLoops,
                                 endAnimation, endReverse, endStartFrame);
    }
    
    public String getStartAnimation() {
        return startAnimation;
    }
    
    public boolean isStartLoop() {
        return startLoop;
    }
    
    public Array<String> getLoopAnimations() {
        return loopAnimations;
    }
    
    public Array<Boolean> getLoopAnimationLoops() {
        return loopAnimationLoops;
    }
    
    public String getEndAnimation() {
        return endAnimation;
    }
    
    public boolean isEndReverse() {
        return endReverse;
    }
    
    public int getEndStartFrame() {
        return endStartFrame;
    }
}

