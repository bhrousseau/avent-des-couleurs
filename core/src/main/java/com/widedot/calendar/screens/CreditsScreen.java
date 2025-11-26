package com.widedot.calendar.screens;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.widedot.calendar.AdventCalendarGame;
import com.widedot.calendar.AdventCalendarScreen;
import com.widedot.calendar.credits.CreditsAnimationData;
import com.widedot.calendar.credits.CreditsData;
import com.widedot.calendar.credits.CreditsElement;
import com.widedot.calendar.credits.CreditsImageData;
import com.widedot.calendar.credits.CreditsTextData;
import com.widedot.calendar.credits.TypewriterText;
import com.widedot.calendar.display.DisplayConfig;
import com.widedot.calendar.display.ViewportManager;
import com.widedot.calendar.ui.DialogueCharacter;
import com.widedot.calendar.utils.CarlitoFontManager;
import com.widedot.calendar.utils.ResourceManager;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;

/**
 * Écran de générique de fin
 */
public class CreditsScreen implements Screen {
    private static final float EPSILON = 0.001f;
    private final Game game;
    private final AdventCalendarGame adventGame;
    private final CreditsData creditsData;
    
    private OrthographicCamera camera;
    private Viewport viewport;
    private SpriteBatch batch;
    
    private Music music;
    private float elapsedTime;
    private boolean isFinished;
    private boolean isFadingOut;
    private float fadeOutTime;
    private float fadeOutStartTime;
    private float fadeOutDuration;
    
    // Ressources chargées
    private BitmapFont font; // Font unique Carlito (comme DialogueBox)
    private ObjectMap<String, Texture> textures;
    
    // Éléments actifs
    private Array<ActiveElement> activeElements;
    
    private static class ActiveElement {
        final CreditsElement element;
        float localTime; // Temps depuis le début de cet élément
        TypewriterText typewriter; // null si pas de typewriter
        DialogueCharacter animationCharacter; // Pour les animations
        TextureRegion currentFrame; // Pour les animations
        
        ActiveElement(CreditsElement element) {
            this.element = element;
            this.localTime = 0.0f;
            this.typewriter = null;
            this.animationCharacter = null;
            this.currentFrame = null;
        }
    }
    
    public CreditsScreen(AdventCalendarGame adventGame, String creditsJsonPath) {
        this.game = adventGame;
        this.adventGame = adventGame;
        
        // Charger les données
        creditsData = CreditsData.load(creditsJsonPath);
        if (creditsData == null) {
            Gdx.app.error("CreditsScreen", "Impossible de charger les crédits");
            isFinished = true;
        } else {
            isFinished = false;
        }
        
        // Initialiser les ressources
        textures = new ObjectMap<>();
        activeElements = new Array<>();
        
        // Initialiser la font Carlito (comme DialogueBox)
        CarlitoFontManager.initialize();
        font = CarlitoFontManager.getFont();
        
        // Initialiser la caméra et le viewport
        camera = new OrthographicCamera();
        viewport = ViewportManager.createViewport(camera);
        batch = new SpriteBatch();
        
        elapsedTime = 0.0f;
        isFadingOut = false;
        fadeOutTime = 0.0f;
        fadeOutStartTime = 0.0f;
        fadeOutDuration = 0.0f;
        
        // Charger les ressources
        if (creditsData != null) {
            loadResources();
            calculateMusicFadeOut();
            startMusic();
        }
    }
    
    private void loadResources() {
        ResourceManager resourceManager = ResourceManager.getInstance();
        
        // Charger toutes les ressources nécessaires
        for (CreditsElement element : creditsData.getElements()) {
            switch (element.getType()) {
                case TEXT:
                    // La font est déjà initialisée (Carlito unique)
                    break;
                case IMAGE:
                    CreditsImageData imageData = element.getImageData();
                    String imagePath = imageData.getPath();
                    if (!textures.containsKey(imagePath)) {
                        textures.put(imagePath, resourceManager.getTexture(imagePath));
                    }
                    break;
                case ANIMATION:
                    // Les animations seront créées lors de l'activation de l'élément
                    break;
            }
        }
    }
    
    private void calculateMusicFadeOut() {
        if (creditsData == null || creditsData.getElements().size == 0) {
            return;
        }
        
        // Trouver le dernier élément (celui qui se termine le plus tard)
        CreditsElement lastElement = null;
        float maxEndTime = 0.0f;
        
        for (CreditsElement element : creditsData.getElements()) {
            float endTime;
            String groupId = element.getGroupId();
            if (groupId != null && !groupId.isEmpty()) {
                // Pour les éléments de groupe, utiliser groupStartTime + groupDuration
                Float groupDuration = element.getGroupDuration();
                if (groupDuration != null) {
                    float groupStartTime = element.getStartTime() - element.getOffset();
                    endTime = groupStartTime + groupDuration;
                } else {
                    endTime = element.getStartTime() + element.getDuration();
                }
            } else {
                endTime = element.getStartTime() + element.getDuration();
            }
            
            if (endTime > maxEndTime) {
                maxEndTime = endTime;
                lastElement = element;
            }
        }
        
        if (lastElement != null) {
            // Calculer quand le fade out commence : fin de l'élément - fadeOut
            float lastElementEndTime;
            String groupId = lastElement.getGroupId();
            if (groupId != null && !groupId.isEmpty()) {
                Float groupDuration = lastElement.getGroupDuration();
                if (groupDuration != null) {
                    float groupStartTime = lastElement.getStartTime() - lastElement.getOffset();
                    lastElementEndTime = groupStartTime + groupDuration;
                } else {
                    lastElementEndTime = lastElement.getStartTime() + lastElement.getDuration();
                }
            } else {
                lastElementEndTime = lastElement.getStartTime() + lastElement.getDuration();
            }
            
            fadeOutStartTime = lastElementEndTime - lastElement.getFadeOut();
            fadeOutDuration = lastElement.getFadeOut();
        }
    }
    
    private void startMusic() {
        if (creditsData.getMusicPath() != null) {
            try {
                music = Gdx.audio.newMusic(Gdx.files.internal(creditsData.getMusicPath()));
                if (music != null) {
                    music.setLooping(false);
                    music.setVolume(1.0f);
                    music.play();
                }
            } catch (Exception e) {
                Gdx.app.error("CreditsScreen", "Erreur lors du chargement de la musique: " + e.getMessage());
            }
        }
    }
    
    @Override
    public void show() {
        Gdx.app.log("CreditsScreen", "Credits screen shown");
    }
    
    @Override
    public void render(float delta) {
        if (isFinished) {
            returnToCalendar();
            return;
        }
        
        elapsedTime += delta;
        
        // Gérer le fade out de la musique (synchronisé avec le dernier élément)
        if (isFadingOut) {
            fadeOutTime += delta;
            if (music != null && music.isPlaying()) {
                if (fadeOutDuration > 0.0f) {
                    float fadeProgress = fadeOutTime / fadeOutDuration;
                    if (fadeProgress >= 1.0f - EPSILON) {
                        music.stop();
                        isFinished = true;
                        return;
                    } else {
                        music.setVolume(1.0f - fadeProgress);
                    }
                } else {
                    music.stop();
                    isFinished = true;
                    return;
                }
            } else {
                isFinished = true;
                return;
            }
        } else {
            // Vérifier si on doit démarrer le fade out (quand le dernier élément commence son fade out)
            if (fadeOutStartTime > 0.0f && elapsedTime >= fadeOutStartTime - EPSILON) {
                // Démarrer le fade out
                isFadingOut = true;
                fadeOutTime = 0.0f;
            } else if (creditsData != null && elapsedTime >= creditsData.getTotalDuration() - EPSILON) {
                // Fallback : si le calcul du fade out a échoué, utiliser la fin du script
                isFinished = true;
                if (music != null && music.isPlaying()) {
                    music.stop();
                }
                return;
            }
        }
        
        // Mettre à jour les éléments actifs
        updateActiveElements(delta);
        
        // Vérifier les nouveaux éléments à activer
        checkNewElements();
        
        // Rendu
        Gdx.gl.glClearColor(
            creditsData.getBackgroundColor().r,
            creditsData.getBackgroundColor().g,
            creditsData.getBackgroundColor().b,
            creditsData.getBackgroundColor().a
        );
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        
        viewport.apply();
        camera.update();
        batch.setProjectionMatrix(camera.combined);
        
        batch.begin();
        
        // Rendre dans l'ordre : images, animations, texte
        renderImages();
        renderAnimations();
        renderTexts();
        
        batch.end();
    }
    
    private void updateActiveElements(float delta) {
        Array<ActiveElement> toRemove = new Array<>();
        
        // Epsilon pour les comparaisons de floats (important pour HTML/GWT)
        final float EPSILON = 0.001f;
        
        for (ActiveElement active : activeElements) {
            active.localTime += delta;
            
            // Mettre à jour le typewriter si présent
            if (active.typewriter != null) {
                active.typewriter.update(delta);
            }
            
            // Mettre à jour les animations
            if (active.element.getType() == CreditsElement.Type.ANIMATION && active.animationCharacter != null) {
                active.animationCharacter.update(delta);
                TextureRegion frame = active.animationCharacter.getCurrentFrame();
                if (frame != null) {
                    active.currentFrame = frame;
                }
            }
            
            // Calculer le temps de fin de l'élément
            float endTime;
            String groupId = active.element.getGroupId();
            if (groupId != null && !groupId.isEmpty()) {
                // Pour les éléments de groupe, utiliser la fin du groupe
                Float groupDuration = active.element.getGroupDuration();
                if (groupDuration != null) {
                    float groupStartTime = active.element.getStartTime() - active.element.getOffset();
                    endTime = groupStartTime + groupDuration;
                    // Vérifier si on a dépassé la fin du groupe (avec epsilon pour éviter les problèmes de précision)
                    if (elapsedTime >= endTime - EPSILON) {
                        // Disposer l'animation si présente
                        if (active.animationCharacter != null) {
                            active.animationCharacter.dispose();
                        }
                        toRemove.add(active);
                        continue;
                    }
                } else {
                    endTime = active.element.getStartTime() + active.element.getDuration();
                }
            } else {
                endTime = active.element.getStartTime() + active.element.getDuration();
            }
            
            // Vérifier si l'élément est terminé (fallback pour éléments normaux)
            if (active.localTime >= active.element.getDuration() - EPSILON) {
                // Disposer l'animation si présente
                if (active.animationCharacter != null) {
                    active.animationCharacter.dispose();
                }
                toRemove.add(active);
            }
        }
        
        activeElements.removeAll(toRemove, true);
    }
    
    private void checkNewElements() {
        if (creditsData == null) {
            return;
        }
        
        // Epsilon pour les comparaisons de floats (important pour HTML/GWT)
        final float EPSILON = 0.001f;
        
        for (CreditsElement element : creditsData.getElements()) {
            // Calculer le temps de fin de l'élément
            float endTime;
            String groupId = element.getGroupId();
            if (groupId != null && !groupId.isEmpty()) {
                // Pour les éléments de groupe, utiliser la fin du groupe
                Float groupDuration = element.getGroupDuration();
                if (groupDuration != null) {
                    float groupStartTime = element.getStartTime() - element.getOffset();
                    endTime = groupStartTime + groupDuration;
                } else {
                    endTime = element.getStartTime() + element.getDuration();
                }
            } else {
                endTime = element.getStartTime() + element.getDuration();
            }
            
            // Vérifier si l'élément doit commencer (avec epsilon pour éviter les problèmes de précision)
            if (elapsedTime >= element.getStartTime() - EPSILON && elapsedTime < endTime - EPSILON) {
                // Vérifier si l'élément n'est pas déjà actif
                boolean alreadyActive = false;
                for (ActiveElement active : activeElements) {
                    if (active.element == element) {
                        alreadyActive = true;
                        break;
                    }
                }
                
                if (!alreadyActive) {
                    ActiveElement active = new ActiveElement(element);
                    
                    // Initialiser le typewriter si nécessaire
                    if (element.getType() == CreditsElement.Type.TEXT) {
                        CreditsTextData textData = element.getTextData();
                        if (textData.isTypewriter()) {
                            if (textData.hasSegments()) {
                                active.typewriter = new TypewriterText(textData.getSegments(), textData.getTypewriterSpeed());
                            } else {
                                // Typewriter pour texte simple - créer un segment unique
                                Array<CreditsTextData.TextSegment> singleSegment = new Array<>();
                                singleSegment.add(new CreditsTextData.TextSegment(textData.getSimpleText(), textData.getDefaultColor()));
                                active.typewriter = new TypewriterText(singleSegment, textData.getTypewriterSpeed());
                            }
                        }
                    }
                    
                    // Initialiser l'animation si nécessaire
                    if (element.getType() == CreditsElement.Type.ANIMATION) {
                        CreditsAnimationData animData = element.getAnimationData();
                        try {
                            DialogueCharacter character = new DialogueCharacter(animData.getAtlasPath(), 400.0f);
                            if (animData.isReverse()) {
                                // Jouer l'animation à l'envers
                                character.playAnimationReversed(animData.getAnimationName());
                            } else {
                                // Jouer l'animation normalement
                                character.playAnimation(animData.getAnimationName(), animData.isLoop());
                            }
                            active.animationCharacter = character;
                            active.currentFrame = character.getCurrentFrame();
                        } catch (Exception e) {
                            Gdx.app.error("CreditsScreen", "Erreur lors du chargement de l'animation: " + e.getMessage());
                        }
                    }
                    
                    activeElements.add(active);
                }
            }
        }
    }
    
    private void renderImages() {
        float worldWidth = viewport.getWorldWidth();
        float worldHeight = viewport.getWorldHeight();
        float centerX = worldWidth / 2.0f;
        float centerY = worldHeight / 2.0f;
        
        for (ActiveElement active : activeElements) {
            if (active.element.getType() != CreditsElement.Type.IMAGE) {
                continue;
            }
            
            CreditsImageData imageData = active.element.getImageData();
            Texture texture = textures.get(imageData.getPath());
            if (texture == null) {
                continue;
            }
            
            float alpha = calculateAlpha(active);
            if (alpha <= 0.0f) {
                continue;
            }
            
            // Calculer les dimensions : scaleX/scaleY sont relatifs au viewport (comme x et y en -1..1)
            // Priorité à scaleX si présent, sinon scaleY
            float imageWidth;
            float imageHeight;
            float textureAspect = texture.getWidth() / (float) texture.getHeight();
            
            if (imageData.getScaleX() != null) {
                // scaleX défini : priorité à la largeur
                imageWidth = worldWidth * imageData.getScaleX();
                imageHeight = imageWidth / textureAspect;
            } else if (imageData.getScaleY() != null) {
                // scaleY défini : priorité à la hauteur
                imageHeight = worldHeight * imageData.getScaleY();
                imageWidth = imageHeight * textureAspect;
            } else {
                // Par défaut (ne devrait pas arriver avec le nouveau système)
                imageHeight = worldHeight * 0.4f;
                imageWidth = imageHeight * textureAspect;
            }
            
            // Convertir coordonnées normalisées en positions réelles
            // x: -1.0 (gauche) à 1.0 (droite), 0 = centre
            // y: -1.0 (bas) à 1.0 (haut), 0 = centre
            float normalizedX = active.element.getX();
            float normalizedY = active.element.getY();
            float realX = centerX + normalizedX * (worldWidth / 2.0f);
            float realY = centerY + normalizedY * (worldHeight / 2.0f);
            
            float x = imageData.getActualX(realX, imageWidth);
            float y = imageData.getActualY(realY, imageHeight);
            
            Color oldColor = batch.getColor();
            batch.setColor(1.0f, 1.0f, 1.0f, alpha);
            batch.draw(texture, x, y, imageWidth, imageHeight);
            batch.setColor(oldColor);
        }
    }
    
    private void renderAnimations() {
        float worldWidth = viewport.getWorldWidth();
        float worldHeight = viewport.getWorldHeight();
        float centerX = worldWidth / 2.0f;
        float centerY = worldHeight / 2.0f;
        
        for (ActiveElement active : activeElements) {
            if (active.element.getType() != CreditsElement.Type.ANIMATION) {
                continue;
            }
            
            if (active.currentFrame == null) {
                continue;
            }
            
            CreditsAnimationData animData = active.element.getAnimationData();
            float alpha = calculateAlpha(active);
            if (alpha <= 0.0f) {
                continue;
            }
            
            // Calculer les dimensions : scaleX/scaleY sont relatifs au viewport (comme x et y en -1..1)
            // Priorité à scaleX si présent, sinon scaleY
            float animWidth;
            float animHeight;
            float frameAspect = active.currentFrame.getRegionWidth() / (float) active.currentFrame.getRegionHeight();
            
            if (animData.getScaleX() != null) {
                // scaleX défini : priorité à la largeur
                animWidth = worldWidth * animData.getScaleX();
                animHeight = animWidth / frameAspect;
            } else if (animData.getScaleY() != null) {
                // scaleY défini : priorité à la hauteur
                animHeight = worldHeight * animData.getScaleY();
                animWidth = animHeight * frameAspect;
            } else {
                // Par défaut (ne devrait pas arriver avec le nouveau système)
                animHeight = worldHeight * 0.3f;
                animWidth = animHeight * frameAspect;
            }
            
            // Convertir coordonnées normalisées en positions réelles
            // x: -1.0 (gauche) à 1.0 (droite), 0 = centre
            // y: -1.0 (bas) à 1.0 (haut), 0 = centre
            float normalizedX = active.element.getX();
            float normalizedY = active.element.getY();
            float realX = centerX + normalizedX * (worldWidth / 2.0f);
            float realY = centerY + normalizedY * (worldHeight / 2.0f);
            
            // Utiliser la même logique d'ancrage que pour les images
            CreditsImageData.Anchor anchor = animData.getAnchor();
            float x = CreditsImageData.getActualX(realX, animWidth, anchor);
            float y = CreditsImageData.getActualY(realY, animHeight, anchor);
            
            Color oldColor = batch.getColor();
            batch.setColor(1.0f, 1.0f, 1.0f, alpha);
            batch.draw(active.currentFrame, x, y, animWidth, animHeight);
            batch.setColor(oldColor);
        }
    }
    
    private void renderTexts() {
        float worldWidth = viewport.getWorldWidth();
        float worldHeight = viewport.getWorldHeight();
        float centerX = worldWidth / 2.0f;
        float centerY = worldHeight / 2.0f;
        
        // Sauvegarder l'échelle originale et le shader une seule fois
        float originalScaleX = font.getData().scaleX;
        float originalScaleY = font.getData().scaleY;
        ShaderProgram originalShader = batch.getShader();
        
        // Utiliser le shader Distance Field pour le texte (comme DialogueBox)
        batch.setShader(CarlitoFontManager.getShader());
        
        for (ActiveElement active : activeElements) {
            if (active.element.getType() != CreditsElement.Type.TEXT) {
                continue;
            }
            
            CreditsTextData textData = active.element.getTextData();
            float alpha = calculateAlpha(active);
            if (alpha <= 0.0f) {
                continue;
            }
            
            // Appliquer l'échelle pour cet élément
            font.getData().setScale(textData.getScale());
            
            String textToRender;
            if (textData.isTypewriter() && active.typewriter != null) {
                textToRender = active.typewriter.getVisibleText();
            } else {
                textToRender = textData.getFullText();
            }
            
            if (textToRender == null || textToRender.isEmpty()) {
                continue;
            }
            
            // Convertir coordonnées normalisées en positions réelles
            // x: -1.0 (gauche) à 1.0 (droite), 0 = centre
            // y: -1.0 (bas) à 1.0 (haut), 0 = centre
            float normalizedX = active.element.getX();
            float normalizedY = active.element.getY();
            float realX = centerX + normalizedX * (worldWidth / 2.0f);
            float realY = centerY + normalizedY * (worldHeight / 2.0f);
            
            // Calculer la position X selon la justification
            float textX = calculateTextX(realX, textToRender, textData.getAlign());
            
            // Rendu avec segments colorés ou couleur simple
            if (textData.hasSegments()) {
                if (textData.isTypewriter() && active.typewriter != null) {
                    renderTextWithTypewriter(active, textData, alpha, textX, realY);
                } else {
                    renderTextWithSegments(active, textData, textToRender, alpha, textX, realY);
                }
            } else {
                // Texte simple avec couleur par défaut (comme DialogueBox utilise font.setColor)
                font.setColor(textData.getDefaultColor().r, textData.getDefaultColor().g, 
                             textData.getDefaultColor().b, textData.getDefaultColor().a * alpha);
                font.draw(batch, textToRender, textX, realY);
            }
        }
        
        // Restaurer l'échelle et le shader une seule fois à la fin
        font.getData().setScale(originalScaleX, originalScaleY);
        batch.setShader(originalShader);
    }
    
    private void renderTextWithTypewriter(ActiveElement active, CreditsTextData textData, float alpha, float x, float y) {
        if (active.typewriter == null) {
            return;
        }
        
        String visibleText = active.typewriter.getVisibleText();
        
        // Pour le typewriter, on calcule la position selon la justification du texte visible
        // Le texte visible doit être justifié de la même manière que le texte complet
        float startX = calculateTextX(x, visibleText, textData.getAlign());
        
        float currentX = startX;
        
        // Rendre caractère par caractère avec la couleur appropriée (comme DialogueBox utilise font.setColor)
        for (int i = 0; i < visibleText.length(); i++) {
            Color charColor = active.typewriter.getColorForChar(i);
            font.setColor(charColor.r, charColor.g, charColor.b, charColor.a * alpha);
            
            char c = visibleText.charAt(i);
            GlyphLayout layout = new GlyphLayout(font, String.valueOf(c));
            font.draw(batch, layout, currentX, y);
            currentX += layout.width;
        }
    }
    
    private void renderTextWithSegments(ActiveElement active, CreditsTextData textData, String fullText, float alpha, float x, float y) {
        if (!textData.hasSegments()) {
            return;
        }
        
        // Calculer la largeur totale des segments pour la justification
        float totalWidth = 0.0f;
        for (CreditsTextData.TextSegment segment : textData.getSegments()) {
            GlyphLayout layout = new GlyphLayout(font, segment.text);
            totalWidth += layout.width;
        }
        
        // Calculer la position de départ selon la justification
        float startX = calculateTextX(x, fullText, textData.getAlign());
        
        float currentX = startX;
        
        // Rendre segment par segment (comme DialogueBox utilise font.setColor)
        for (CreditsTextData.TextSegment segment : textData.getSegments()) {
            Color segmentColor = segment.color;
            font.setColor(segmentColor.r, segmentColor.g, segmentColor.b, segmentColor.a * alpha);
            
            GlyphLayout layout = new GlyphLayout(font, segment.text);
            font.draw(batch, layout, currentX, y);
            currentX += layout.width;
        }
    }
    
    /**
     * Calcule la position X du texte selon la justification
     */
    private float calculateTextX(float baseX, String text, CreditsTextData.Align align) {
        GlyphLayout layout = new GlyphLayout(font, text);
        switch (align) {
            case CENTER:
                return baseX - layout.width / 2.0f;
            case RIGHT:
                return baseX - layout.width;
            case LEFT:
            default:
                return baseX;
        }
    }
    
    private float calculateAlpha(ActiveElement active) {
        CreditsElement element = active.element;
        float fadeIn = element.getFadeIn();
        float fadeOut = element.getFadeOut();
        float duration = element.getDuration();
        float localTime = active.localTime;
        
        if (localTime < fadeIn) {
            // Fade in
            return localTime / fadeIn;
        } else if (localTime > duration - fadeOut) {
            // Fade out
            float fadeOutStart = duration - fadeOut;
            return 1.0f - ((localTime - fadeOutStart) / fadeOut);
        } else {
            // Pleine opacité
            return 1.0f;
        }
    }
    
    private void returnToCalendar() {
        if (adventGame != null) {
            Screen calendarScreen = new AdventCalendarScreen(adventGame);
            game.setScreen(new TransitionScreen(game, calendarScreen));
        }
    }
    
    @Override
    public void resize(int width, int height) {
        viewport = ViewportManager.updateViewportWithReconfiguration(viewport, width, height);
    }
    
    @Override
    public void pause() {
        if (music != null && music.isPlaying()) {
            music.pause();
        }
    }
    
    @Override
    public void resume() {
        if (music != null && !music.isPlaying()) {
            music.play();
        }
    }
    
    @Override
    public void hide() {
    }
    
    @Override
    public void dispose() {
        if (music != null) {
            music.dispose();
        }
        
        // Disposer toutes les animations actives
        for (ActiveElement active : activeElements) {
            if (active.animationCharacter != null) {
                active.animationCharacter.dispose();
            }
        }
        activeElements.clear();
        
        batch.dispose();
        // Les textures et fonts sont gérées par ResourceManager, pas besoin de les disposer ici
    }
}

