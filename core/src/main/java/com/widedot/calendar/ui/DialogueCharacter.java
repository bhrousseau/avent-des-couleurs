package com.widedot.calendar.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.widedot.calendar.utils.ResourceManager;

/**
 * Gère un personnage avec ses animations pour les dialogues
 * Charge automatiquement les animations depuis un atlas
 */
public class DialogueCharacter {
    private static final float DEFAULT_FRAME_DURATION = 1.0f / 16.0f; // Durée par frame en secondes (16 fps = 0.0625s)
    
    private TextureAtlas atlas;
    private ObjectMap<String, Animation<TextureRegion>> animations;
    private Animation<TextureRegion> currentAnimation;
    private float stateTime;
    private TextureRegion currentFrame;
    private Sprite currentSprite; // Sprite pour le dessin (gère automatiquement offsets et dimensions originales)
    private String currentAnimationName;
    private Animation.PlayMode currentPlayMode;
    private boolean isPaused; // Flag pour gérer la pause
    
    // Bounds pour les clics
    private Rectangle bounds;
    private float characterSize;
    
    // Dimensions de référence pour le calcul de l'échelle (toutes les frames ont la même taille originale)
    private float referenceOrigWidth;
    private float referenceOrigHeight;
    private boolean referenceInitialized;
    
    // Flip horizontal
    private boolean flipX;
    
    /**
     * Constructeur
     * @param atlasPath Chemin vers l'atlas (ex: "images/characters/master/master.atlas", "images/characters/star/star.atlas")
     * @param characterSize Taille du personnage pour les bounds
     */
    public DialogueCharacter(String atlasPath, float characterSize) {
        this.characterSize = characterSize;
        this.bounds = new Rectangle();
        
        // Charger l'atlas via ResourceManager
        ResourceManager resourceManager = ResourceManager.getInstance();
        this.atlas = resourceManager.getTextureAtlas(atlasPath);
        
        // Initialiser les animations
        this.animations = new ObjectMap<>();
        this.stateTime = 0f;
        this.currentFrame = null;
        this.currentSprite = null;
        this.currentPlayMode = Animation.PlayMode.LOOP;
        this.isPaused = false;
        this.referenceInitialized = false;
        this.referenceOrigWidth = 0f;
        this.referenceOrigHeight = 0f;
        this.flipX = false;
        
        // Détecter et charger automatiquement les animations
        loadAnimations();
    }
    
    /**
     * Détecte et charge automatiquement toutes les animations depuis l'atlas
     * Format attendu : {animationName}/{characterName}_{frameNumber}_
     * Exemple : "clap/master_00025_", "talk/star_00001_", "talk 1/master._00001_"
     */
    private void loadAnimations() {
        // Parcourir toutes les régions de l'atlas
        Array<TextureAtlas.AtlasRegion> regions = atlas.getRegions();
        
        // Grouper les régions par nom d'animation
        ObjectMap<String, Array<TextureAtlas.AtlasRegion>> animationGroups = new ObjectMap<>();
        
        for (TextureAtlas.AtlasRegion region : regions) {
            String regionName = region.name;
            
            // Extraire le nom de l'animation (partie avant le premier '/')
            int slashIndex = regionName.indexOf('/');
            if (slashIndex < 0) {
                // Pas de slash, ignorer cette région
                continue;
            }
            
            String animationName = regionName.substring(0, slashIndex);
            
            // Ajouter la région au groupe correspondant
            if (!animationGroups.containsKey(animationName)) {
                animationGroups.put(animationName, new Array<TextureAtlas.AtlasRegion>());
            }
            animationGroups.get(animationName).add(region);
        }
        
        // Créer une Animation pour chaque groupe
        for (ObjectMap.Entry<String, Array<TextureAtlas.AtlasRegion>> entry : animationGroups) {
            String animationName = entry.key;
            Array<TextureAtlas.AtlasRegion> animationRegions = entry.value;
            
            // Trier les régions par numéro de frame
            // Le numéro est après le nom du personnage (master, star, etc.) et avant le dernier "_"
            // Formats possibles : "master_00025_", "master._00001_", "star_00001_"
            animationRegions.sort((r1, r2) -> {
                String name1 = r1.name;
                String name2 = r2.name;
                
                // Extraire le numéro de frame
                // Chercher le pattern : nomPersonnage_00001_ ou nomPersonnage._00001_
                // Le numéro est entre le premier "_" après le nom et le dernier "_"
                
                // Trouver le premier "_" (après le nom du personnage)
                int underscore1 = name1.indexOf('_');
                int underscore2 = name2.indexOf('_');
                
                if (underscore1 < 0 || underscore2 < 0) {
                    return 0;
                }
                
                // Le numéro commence après le premier "_"
                int start1 = underscore1 + 1;
                int start2 = underscore2 + 1;
                
                // Trouver la fin du numéro (avant le dernier "_")
                int end1 = name1.lastIndexOf('_');
                int end2 = name2.lastIndexOf('_');
                
                if (end1 < start1 || end2 < start2) {
                    return 0;
                }
                
                try {
                    String numStr1 = name1.substring(start1, end1);
                    String numStr2 = name2.substring(start2, end2);
                    
                    int num1 = Integer.parseInt(numStr1);
                    int num2 = Integer.parseInt(numStr2);
                    
                    return Integer.compare(num1, num2);
                } catch (NumberFormatException e) {
                    return 0;
                }
            });
            
            // Créer l'animation
            Animation<TextureRegion> animation = new Animation<>(
                DEFAULT_FRAME_DURATION,
                animationRegions,
                Animation.PlayMode.LOOP
            );
            
            animations.put(animationName, animation);
            
            // Initialiser la référence avec la première frame de la première animation (pour les dimensions)
            if (!referenceInitialized && animationRegions.size > 0) {
                TextureAtlas.AtlasRegion firstRegion = animationRegions.get(0);
                referenceOrigWidth = firstRegion.originalWidth;
                referenceOrigHeight = firstRegion.originalHeight;
                referenceInitialized = true;
            }
        }
    }
    
    /**
     * Joue une animation
     * @param animationName Nom de l'animation (ex: "clap", "talk 1", "talk start")
     * @param loop true pour boucler, false pour jouer une fois
     */
    public void playAnimation(String animationName, boolean loop) {
        Animation<TextureRegion> animation = animations.get(animationName);
        if (animation == null) {
            Gdx.app.error("DialogueCharacter", "Animation non trouvée: " + animationName + " (animations disponibles: " + (animations != null ? animations.keys().toArray().toString() : "null") + ")");
            return;
        }
        
        this.currentAnimation = animation;
        this.currentAnimationName = animationName;
        this.stateTime = 0f;
        this.isPaused = false; // Réinitialiser la pause
        
        // Définir le mode de lecture
        if (loop) {
            this.currentPlayMode = Animation.PlayMode.LOOP;
        } else {
            this.currentPlayMode = Animation.PlayMode.NORMAL;
        }
        animation.setPlayMode(this.currentPlayMode);
        
        // Obtenir la première frame et créer le sprite
        this.currentFrame = animation.getKeyFrame(0f, this.currentPlayMode == Animation.PlayMode.LOOP);
        updateSprite();
    }
    
    /**
     * Met l'animation en pause (gèle sur la frame actuelle)
     */
    public void pauseAnimation() {
        this.isPaused = true;
    }
    
    /**
     * Reprend l'animation
     */
    public void resumeAnimation() {
        if (currentAnimation == null) {
            return;
        }
        
        this.isPaused = false;
        
        // S'assurer que le mode de lecture est correctement défini sur l'animation
        currentAnimation.setPlayMode(this.currentPlayMode);
        
        // Si l'animation était terminée (mode NORMAL) et qu'on la reprend,
        // elle va rester sur la dernière frame, ce qui est correct
        // Si l'animation était en mode LOOP, elle va continuer normalement
        // Si l'animation était en mode REVERSED et terminée, elle reste sur la dernière frame (stateTime = 0)
    }
    
    /**
     * Joue une animation à l'envers et s'arrête sur la première frame
     * @param animationName Nom de l'animation (ex: "talk start")
     * @param startFrame Frame de départ (1-based). Si 0 ou négatif, commence à la dernière frame
     */
    public void playAnimationReversed(String animationName, int startFrame) {
        Animation<TextureRegion> animation = animations.get(animationName);
        if (animation == null) {
            Gdx.app.error("DialogueCharacter", "Animation non trouvée: " + animationName);
            return;
        }
        
        this.currentAnimation = animation;
        this.currentAnimationName = animationName;
        
        // Jouer en sens inverse (REVERSED)
        this.currentPlayMode = Animation.PlayMode.REVERSED;
        animation.setPlayMode(this.currentPlayMode);
        
        // Calculer le stateTime initial
        // En mode REVERSED : stateTime = 0 = dernière frame, stateTime = duration = première frame
        // Si startFrame > 0, commencer à cette frame (1-based)
        // Frame N (dernière) = stateTime = 0
        // Frame 1 (première) = stateTime = duration
        // Frame startFrame = stateTime = (N - startFrame) * DEFAULT_FRAME_DURATION
        float animationDuration = animation.getAnimationDuration();
        // Calculer le nombre de frames à partir de la durée (plus sûr que getKeyFrames())
        int totalFrames = Math.round(animationDuration / DEFAULT_FRAME_DURATION);
        
        if (startFrame > 0 && startFrame <= totalFrames) {
            // Calculer le stateTime pour commencer à la frame startFrame
            // En mode REVERSED, on compte depuis la fin
            int frameIndex = startFrame - 1; // Convertir en 0-based
            int framesFromEnd = totalFrames - 1 - frameIndex;
            this.stateTime = framesFromEnd * DEFAULT_FRAME_DURATION;
            
            // S'assurer que stateTime ne dépasse pas la durée
            if (this.stateTime > animationDuration) {
                this.stateTime = animationDuration;
            }
        } else {
            // Commencer à la dernière frame (comportement par défaut)
            this.stateTime = 0f;
        }
        
        this.isPaused = false; // S'assurer que l'animation n'est pas en pause
        
        // L'animation va jouer à l'envers dans update() jusqu'à ce qu'elle soit terminée
        // puis s'arrêter automatiquement sur la première frame (stateTime = duration)
        
        // Obtenir la frame correspondant au stateTime initial
        this.currentFrame = animation.getKeyFrame(this.stateTime, false);
        updateSprite();
    }
    
    /**
     * Joue une animation à l'envers et s'arrête sur la première frame (commence à la dernière frame)
     * @param animationName Nom de l'animation (ex: "talk start")
     */
    public void playAnimationReversed(String animationName) {
        playAnimationReversed(animationName, 0);
    }
    
    /**
     * Met à jour l'animation
     * @param delta Temps écoulé depuis la dernière frame
     */
    public void update(float delta) {
        if (currentAnimation == null) {
            return;
        }
        
        // Mettre à jour le stateTime seulement si l'animation n'est pas en pause
        if (!isPaused) {
            stateTime += delta;
            
            // Si on joue en mode REVERSED et que l'animation est terminée, s'arrêter sur la première frame
            if (currentPlayMode == Animation.PlayMode.REVERSED) {
                float animationDuration = currentAnimation.getAnimationDuration();
                if (stateTime >= animationDuration - 0.001f) {
                    // L'animation est terminée, mettre stateTime à animationDuration pour rester sur la première frame
                    // (en mode REVERSED, stateTime = 0 = dernière frame, stateTime = duration = première frame)
                    stateTime = animationDuration;
                    // Mettre en pause pour rester sur la première frame
                    isPaused = true;
                }
            }
        }
        
        // Obtenir la frame actuelle avec le bon mode de lecture
        boolean looping = (currentPlayMode == Animation.PlayMode.LOOP);
        TextureRegion newFrame = currentAnimation.getKeyFrame(stateTime, looping);
        
        // Mettre à jour le sprite seulement si la frame a changé
        if (newFrame != currentFrame) {
            currentFrame = newFrame;
            updateSprite();
        }
    }
    
    /**
     * Met à jour le sprite à partir de la frame actuelle
     * Utilise atlas.createSprite() pour obtenir un AtlasSprite qui gère automatiquement les offsets
     */
    private void updateSprite() {
        if (currentFrame == null) {
            currentSprite = null;
            return;
        }
        
        // Utiliser atlas.createSprite() pour obtenir un AtlasSprite qui gère automatiquement les offsets
        if (currentFrame instanceof TextureAtlas.AtlasRegion) {
            TextureAtlas.AtlasRegion atlasRegion = (TextureAtlas.AtlasRegion) currentFrame;
            // createSprite() crée un AtlasSprite qui gère automatiquement les offsets et paddings
            currentSprite = atlas.createSprite(atlasRegion.name);
            if (currentSprite == null) {
                // Fallback si createSprite ne trouve pas la région (peut arriver avec certains noms)
                currentSprite = new Sprite(atlasRegion);
            }
        } else {
            currentSprite = new Sprite(currentFrame);
        }
        
        // Mettre à l'échelle le sprite pour correspondre à characterSize
        float[] dimensions = calculateDimensions();
        if (currentSprite != null && referenceInitialized) {
            // Utiliser les dimensions originales pour calculer l'échelle
            float scaleX = dimensions[0] / referenceOrigWidth;
            float scaleY = dimensions[1] / referenceOrigHeight;
            currentSprite.setScale(scaleX, scaleY);
            
            // Appliquer le flip si nécessaire
            currentSprite.setFlip(flipX, false);
        }
    }
    
    /**
     * Obtient la frame actuelle à afficher
     * @return La TextureRegion actuelle
     */
    public TextureRegion getCurrentFrame() {
        return currentFrame;
    }
    
    /**
     * Obtient le sprite actuel pour le dessin
     * Le sprite gère automatiquement les offsets et les dimensions originales
     * @return Le Sprite actuel
     */
    public Sprite getCurrentSprite() {
        return currentSprite;
    }
    
    /**
     * Vérifie si l'animation est en cours de lecture
     * @return true si l'animation est en cours (pas en pause)
     */
    public boolean isPlaying() {
        return currentAnimation != null && !isPaused;
    }
    
    /**
     * Vérifie si l'animation est en pause
     * @return true si l'animation est en pause
     */
    public boolean isPaused() {
        return isPaused;
    }
    
    /**
     * Vérifie si l'animation est terminée (seulement valide pour les animations non-loop)
     * @return true si l'animation est terminée
     */
    public boolean isAnimationFinished() {
        return currentAnimation != null && currentAnimation.isAnimationFinished(stateTime);
    }
    
    /**
     * Obtient le nom de l'animation actuelle
     * @return Le nom de l'animation
     */
    public String getCurrentAnimationName() {
        return currentAnimationName;
    }
    
    /**
     * Vérifie si une animation existe
     * @param animationName Nom de l'animation
     * @return true si l'animation existe
     */
    public boolean hasAnimation(String animationName) {
        return animations.containsKey(animationName);
    }
    
    /**
     * Obtient les bounds du personnage pour les clics
     * @param x Position X
     * @param y Position Y
     * @param width Largeur
     * @param height Hauteur
     * @return Les bounds
     */
    public Rectangle getBounds(float x, float y, float width, float height) {
        bounds.set(x, y, width, height);
        return bounds;
    }
    
    /**
     * Calcule les dimensions du personnage en respectant les proportions
     * Utilise les dimensions originales (orig) de référence pour maintenir une taille constante
     * Toutes les frames ont la même taille originale (304x384), les différences de size sont dues au recadrage
     * @return Un tableau [width, height]
     */
    public float[] calculateDimensions() {
        if (currentFrame == null || !referenceInitialized) {
            return new float[]{characterSize, characterSize};
        }
        
        // Utiliser les dimensions originales de référence (toutes les frames ont la même taille originale)
        float imageAspectRatio = referenceOrigWidth / referenceOrigHeight;
        
        float charWidth, charHeight;
        if (imageAspectRatio > 1.0f) {
            charWidth = characterSize;
            charHeight = characterSize / imageAspectRatio;
        } else {
            charWidth = characterSize * imageAspectRatio;
            charHeight = characterSize;
        }
        
        return new float[]{charWidth, charHeight};
    }
    
    /**
     * Met à jour la taille du personnage (pour adapter au viewport)
     * @param newSize La nouvelle taille
     */
    public void setCharacterSize(float newSize) {
        if (this.characterSize == newSize) {
            return; // Pas de changement nécessaire
        }
        
        this.characterSize = newSize;
        
        // Mettre à jour le sprite si il existe (utiliser la même logique que updateSprite)
        if (currentSprite != null && referenceInitialized) {
            float[] dimensions = calculateDimensions();
            // Utiliser les dimensions originales pour calculer l'échelle (comme dans updateSprite)
            float scaleX = dimensions[0] / referenceOrigWidth;
            float scaleY = dimensions[1] / referenceOrigHeight;
            currentSprite.setScale(scaleX, scaleY);
        }
    }
    
    /**
     * Configure la position du sprite pour le dessin
     * Le sprite LibGDX (AtlasSprite) gère automatiquement les offsets, donc on positionne simplement le sprite.
     * Toutes les frames seront automatiquement à la bonne position relative grâce à la gestion automatique des offsets.
     * 
     * @param x Position X
     * @param y Position Y
     */
    public void setSpritePosition(float x, float y) {
        if (currentSprite != null) {
            currentSprite.setPosition(x, y);
        }
    }
    
    /**
     * Configure le flip horizontal du sprite
     * @param flipX true pour retourner horizontalement, false sinon
     */
    public void setFlipX(boolean flipX) {
        this.flipX = flipX;
        if (currentSprite != null) {
            currentSprite.setFlip(flipX, false);
        }
    }
    
    /**
     * Libère les ressources
     */
    public void dispose() {
        // L'atlas est géré par ResourceManager, ne pas le disposer ici
        animations.clear();
        currentAnimation = null;
        currentFrame = null;
    }
}

