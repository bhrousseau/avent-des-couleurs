package com.widedot.calendar.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.widedot.calendar.utils.CarlitoFontManager;

/**
 * Composant d'affichage de dialogue avec phrases de victoire et anecdotes
 */
public class DialogueBox {
    // Configuration
    private static final float BACKGROUND_ALPHA = 0.5f; // Opacité réduite pour le fond
    private static final float DIALOGUE_BOX_PADDING = 20f;
    private static final float DIALOGUE_BOX_VERTICAL_PADDING = 260f;
    private static final float CHARACTER_SIZE = 400f;
    private static final float CHARACTER_PADDING = 20f;
    private static final float TYPEWRITER_SPEED = 0.04f; // Secondes par caractère (30ms par caractère)
    private static final float TYPEWRITER_START_DELAY = 0.2f; // Délai avant le début de l'animation des lettres
    private static final float LINE_HEIGHT = 40f; // Hauteur d'une ligne de texte
    private static final float SCROLL_DURATION = 0.3f; // Durée de l'animation de scroll
    private static final int MAX_VISIBLE_LINES = 3; // Nombre de lignes visibles
    private static final float MAX_TEXT_WIDTH_RATIO = 0.4f; // Ratio de largeur max pour le wrapping du texte
    private static final int TRIANGLE_SIZE = 30;
    
    // Texture statique réutilisable pour le fond
    private static Texture backgroundTexture;
    // Texture statique pour le triangle indicateur
    private static Texture triangleTexture;
    
    // Données de conversation
    private com.widedot.calendar.data.AnimationConfig animationConfig; // Configuration d'animation pour les séquences
    private Array<com.widedot.calendar.data.PhraseEntry> currentPhrases;
    private int currentPhraseIndex;
    
    // État d'affichage
    private boolean isVisible; // Visibilité de la boîte de dialogue
    private boolean hasConversation; // Indique s'il y a une conversation (personnage toujours visible)
    private boolean dialogueFinished; // Indique si le dialogue actuel est terminé
    private boolean shouldLoop; // Indique si la conversation doit boucler (personnage reste visible)
    private boolean keepCharacterVisibleForced; // Flag pour forcer la visibilité du personnage (transitions entre séquences)
    
    // Effet machine à écrire
    private int visibleCharacters; // Nombre de caractères visibles
    private int lastVisibleCharacters; // Nombre de caractères visibles à la frame précédente (pour détecter la reprise)
    private float typewriterTimer; // Timer pour l'effet machine à écrire
    private float typewriterStartTimer; // Timer pour le délai avant le début de l'animation
    private boolean typewriterStarted; // Indique si l'animation a commencé
    private boolean typewriterWasPaused; // Indique si le typewriter était en pause à la frame précédente
    
    // Word wrapping et scrolling
    private Array<String> allLines; // Toutes les lignes du texte wrappé (toutes les phrases accumulées)
    private Array<Integer> linePhraseIndices; // Index de la phrase pour chaque ligne
    private Array<Integer> lineCharOffsets; // Offset de caractères pour chaque ligne (relatif à la phrase)
    private int currentLineIndex; // Index de la ligne en cours d'affichage (dans allLines)
    private int firstVisibleLineIndex; // Index de la première ligne visible
    private float scrollProgress; // 0.0 = pas de scroll, 1.0 = scroll terminé
    private boolean isScrolling;
    private boolean isPurgingLines; // Indique qu'on purge les lignes avant une nouvelle phrase
    private float scrollOffset; // Décalage Y pour l'animation
    private float topLineFadeAlpha; // Alpha de la ligne qui sort
    
    // UI
    private BitmapFont font;
    private GlyphLayout layout;
    private DialogueCharacter character;
    private Rectangle characterBounds;
    
    // Dimensions
    private float viewportWidth;
    private float viewportHeight;
    private Viewport viewport;
    
    // Dimensions de la boîte de dialogue (calculées une fois par conversation)
    private float cachedBoxWidth;
    private float cachedBoxHeight;
    private boolean dimensionsCached;
    
    // Position du personnage mise en cache (calculée une fois)
    private float cachedCharacterX;
    private float cachedCharacterY;
    private float cachedCharacterWidth;
    private float cachedCharacterHeight;
    private boolean characterPositionCached;
    private boolean characterPositionRight; // true si le personnage est à droite
    
    // Callback pour les clics sur les boutons
    public interface ButtonClickHandler {
        boolean isButtonClicked(float x, float y);
    }
    
    private ButtonClickHandler buttonClickHandler;
    
    // Callback pour les questions détectées dans les phrases
    public interface QuestionCallback {
        void onQuestionDetected(String questionName);
    }
    
    private QuestionCallback questionCallback;
    
    // Contrôleur d'animation
    private AnimationController animationController;
    
    // Flag pour éviter les appels multiples du callback de question
    private boolean questionCallbackCalled = false;
    
    /**
     * Constructeur
     * @param character Le personnage à afficher (peut être null pour désactiver le personnage)
     */
    public DialogueBox(DialogueCharacter character) {
        this.character = character;
        // Initialiser la texture de fond une seule fois
        if (backgroundTexture == null) {
            Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            pixmap.setColor(Color.WHITE);
            pixmap.fill();
            backgroundTexture = new Texture(pixmap);
            pixmap.dispose();
        }
        
        // Initialiser la texture du triangle indicateur une seule fois
        if (triangleTexture == null) {
            int triangleSize = TRIANGLE_SIZE; // Taille du triangle
            Pixmap trianglePixmap = new Pixmap(triangleSize, triangleSize, Pixmap.Format.RGBA8888);
            trianglePixmap.setColor(Color.WHITE);
            // Dessiner un triangle pointant vers le bas
            // Point 1: sommet en haut (centre)
            int x1 = triangleSize / 2;
            int y1 = triangleSize / 2;
            // Point 2: coin bas gauche
            int x2 = 0;
            int y2 = 0;
            // Point 3: coin bas droit
            int x3 = triangleSize;
            int y3 = 0;
            trianglePixmap.fillTriangle(x1, y1, x2, y2, x3, y3);
            triangleTexture = new Texture(trianglePixmap);
            trianglePixmap.dispose();
        }
        
        // Initialiser la font
        CarlitoFontManager.initialize();
        font = CarlitoFontManager.getFont();
        font.getData().setScale(1.5f);
        layout = new GlyphLayout();
        
        // Initialiser les bounds du personnage
        characterBounds = new Rectangle();
        
        // Initialiser le contrôleur d'animation
        if (character != null) {
            animationController = new AnimationController(character);
        }
        
        isVisible = false;
        hasConversation = false;
        currentPhraseIndex = 0;
        visibleCharacters = 0;
        lastVisibleCharacters = 0;
        typewriterTimer = 0f;
        typewriterStartTimer = 0f;
        typewriterStarted = false;
        typewriterWasPaused = false;
        dialogueFinished = false;
        keepCharacterVisibleForced = false;
        
        // Initialiser les structures pour le scrolling
        allLines = new Array<String>();
        linePhraseIndices = new Array<Integer>();
        lineCharOffsets = new Array<Integer>();
        currentLineIndex = 0;
        firstVisibleLineIndex = 0;
        scrollProgress = 0f;
        isScrolling = false;
        isPurgingLines = false;
        scrollOffset = 0f;
        topLineFadeAlpha = 1.0f;
        
        // Initialiser les dimensions en cache
        cachedBoxWidth = 0f;
        cachedBoxHeight = 0f;
        dimensionsCached = false;
        
        // Initialiser la position du personnage en cache
        cachedCharacterX = 0f;
        cachedCharacterY = 0f;
        cachedCharacterWidth = 0f;
        cachedCharacterHeight = 0f;
        characterPositionCached = false;
    }
    
    /**
     * Initialise la conversation avec des phrases directement (pour les séquences)
     * @param phrases Les phrases à afficher (PhraseEntry avec texte et optionnellement question)
     * @param viewport Le viewport pour la conversion des coordonnées
     * @param positionRight true pour positionner le personnage à droite, false pour à gauche
     * @param animations Configuration des animations (peut être null)
     */
    public void initializeWithPhrases(Array<com.widedot.calendar.data.PhraseEntry> phrases, Viewport viewport, boolean positionRight, com.widedot.calendar.data.AnimationConfig animations, boolean loop) {
        this.viewport = viewport;
        this.viewportWidth = viewport.getWorldWidth();
        this.viewportHeight = viewport.getWorldHeight();
        
        if (phrases == null || phrases.size == 0) {
            setDialogueVisible(false);
            hasConversation = false;
            return;
        }
        
        // Stocker l'information de loop
        this.shouldLoop = loop;
        this.keepCharacterVisibleForced = false; // Réinitialiser le flag à chaque nouvelle conversation
        hasConversation = true;
        
        // Calculer et mettre en cache la position du personnage une fois
        if (character != null) {
            // Réinitialiser le cache si on change de position
            if (characterPositionCached) {
                characterPositionCached = false;
            }
            
            // S'assurer que le sprite est initialisé pour obtenir sa largeur réelle
            Sprite sprite = character.getCurrentSprite();
            if (sprite == null) {
                // Si le sprite n'est pas encore initialisé, forcer une mise à jour
                TextureRegion firstFrame = character.getCurrentFrame();
                if (firstFrame == null) {
                    if (character.hasAnimation("talk start")) {
                        character.playAnimation("talk start", false);
                        character.update(0f);
                    }
                }
                sprite = character.getCurrentSprite();
            }
            
            // Calculer les dimensions théoriques
            float[] dimensions = character.calculateDimensions();
            cachedCharacterWidth = dimensions[0];
            cachedCharacterHeight = dimensions[1];
            
            // Obtenir la largeur réelle du sprite (avec scale et offsets)
            float actualSpriteWidth = cachedCharacterWidth;
            if (sprite != null) {
                // La largeur réelle du sprite après scale
                actualSpriteWidth = sprite.getWidth() * sprite.getScaleX();
            }
            
            // Position selon left/right
            // Calculer la position visible du viewport (en tenant compte du scroll de la caméra)
            float visibleLeft = 0f;
            float visibleRight = viewportWidth;
            
            // Si le viewport a une caméra (pour gérer le scroll), utiliser sa position
            if (viewport.getCamera() != null) {
                float cameraX = viewport.getCamera().position.x;
                visibleLeft = cameraX - viewportWidth / 2f;
                visibleRight = cameraX + viewportWidth / 2f;
            }
            
            float baseX, baseY;
            baseY = CHARACTER_PADDING;
            
            if (positionRight) {
                // Personnage à droite du viewport visible
                baseX = visibleRight - actualSpriteWidth - CHARACTER_PADDING;
            } else {
                // Personnage à gauche du viewport visible
                baseX = visibleLeft + CHARACTER_PADDING;
            }
            
            cachedCharacterX = baseX;
            cachedCharacterY = baseY;
            characterPositionRight = positionRight;
            
            // Utiliser la largeur réelle pour les bounds aussi
            characterBounds.set(baseX, baseY, actualSpriteWidth, cachedCharacterHeight);
            characterPositionCached = true;
        }
        
        // Réinitialiser les lignes pour une nouvelle conversation
        allLines.clear();
        linePhraseIndices.clear();
        lineCharOffsets.clear();
        firstVisibleLineIndex = 0;
        currentLineIndex = 0;
        scrollProgress = 0f;
        isScrolling = false;
        isPurgingLines = false;
        scrollOffset = 0f;
        topLineFadeAlpha = 1.0f;
        
        // Créer une nouvelle Array pour éviter les références partagées
        currentPhrases = new Array<com.widedot.calendar.data.PhraseEntry>();
        for (com.widedot.calendar.data.PhraseEntry phrase : phrases) {
            currentPhrases.add(phrase);
        }
        currentPhraseIndex = 0;
        dialogueFinished = false; // Réinitialiser le flag de fin de dialogue
        questionCallbackCalled = false; // Réinitialiser le flag de callback de question
        setDialogueVisible(true);
        visibleCharacters = 0;
        lastVisibleCharacters = 0;
        typewriterTimer = 0f;
        typewriterStartTimer = 0f;
        typewriterStarted = false;
        typewriterWasPaused = false;
        
        // Réinitialiser le cache des dimensions
        dimensionsCached = false;
        
        // Calculer les dimensions une fois pour toute la conversation
        calculateConversationDimensions(phrases);
        
        // Wrapper le texte en lignes
        wrapCurrentPhraseToLines();
        
        // Stocker la configuration d'animation
        this.animationConfig = animations;
        
        Gdx.app.log("DialogueBox", "initializeWithPhrases - Phrases: " + currentPhrases.size + ", currentPhraseIndex: " + currentPhraseIndex + ", visibleCharacters: " + visibleCharacters);
        
        // Configurer et démarrer l'animation
        if (animations != null) {
            Gdx.app.log("DialogueBox", "initializeWithPhrases - AnimationConfig: start=" + animations.getStartAnimation() + ", loopCount=" + animations.getLoopAnimations().size + ", end=" + animations.getEndAnimation());
        } else {
            Gdx.app.error("DialogueBox", "initializeWithPhrases - AnimationConfig est null !");
        }
        
        if (animationController != null) {
            Gdx.app.log("DialogueBox", "initializeWithPhrases - AnimationController existe, configuration de l'animation");
            animationController.setAnimationConfig(animations);
            animationController.onStart();
        } else {
            Gdx.app.error("DialogueBox", "initializeWithPhrases - AnimationController est null !");
        }
    }
    
    
    /**
     * Wrapper le texte de la phrase actuelle en lignes et les ajouter à la fin
     */
    private void wrapCurrentPhraseToLines() {
        if (currentPhrases == null || currentPhraseIndex >= currentPhrases.size) {
            return;
        }
        
        String fullText = currentPhrases.get(currentPhraseIndex).getText();
        
        // Calculer une largeur max raisonnable
        float maxWidth = viewportWidth * MAX_TEXT_WIDTH_RATIO;
        
        // Diviser le texte en mots
        String[] words = fullText.split(" ");
        StringBuilder currentLine = new StringBuilder();
        Array<String> newLines = new Array<String>(); // Lignes de cette phrase uniquement
        
        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            String testLine = currentLine.length() == 0 ? word : currentLine + " " + word;
            
            layout.setText(font, testLine);
            float testWidth = layout.width;
            
            if (testWidth <= maxWidth) {
                // Le mot tient sur la ligne
                if (currentLine.length() > 0) {
                    currentLine.append(" ");
                }
                currentLine.append(word);
            } else {
                // Le mot ne tient pas, nouvelle ligne
                if (currentLine.length() > 0) {
                    newLines.add(currentLine.toString());
                    currentLine = new StringBuilder(word);
                } else {
                    // Mot trop long, le forcer sur la ligne
                    newLines.add(word);
                    currentLine = new StringBuilder();
                }
            }
        }
        
        // Ajouter la dernière ligne
        if (currentLine.length() > 0) {
            newLines.add(currentLine.toString());
        }
        
        // Ajouter les nouvelles lignes à la fin de allLines
        int startLineIndex = allLines.size;
        int phraseCharOffset = 0; // Offset relatif à la phrase actuelle
        
        for (int i = 0; i < newLines.size; i++) {
            allLines.add(newLines.get(i));
            linePhraseIndices.add(currentPhraseIndex);
            lineCharOffsets.add(phraseCharOffset);
            phraseCharOffset += newLines.get(i).length();
            if (i < newLines.size - 1) {
                phraseCharOffset++; // Espace entre les lignes
            }
        }
        
        // La première ligne de la phrase actuelle devient la ligne courante
        if (newLines.size > 0) {
            currentLineIndex = startLineIndex;
        }
        
        // Réinitialiser le scroll si nécessaire
        scrollProgress = 0f;
        isScrolling = false;
        scrollOffset = 0f;
        topLineFadeAlpha = 1.0f;
    }
    
    /**
     * Calcule les dimensions de la boîte de dialogue pour toute la conversation
     * Cette méthode est appelée une seule fois au début d'une nouvelle conversation
     */
    private void calculateConversationDimensions(Array<com.widedot.calendar.data.PhraseEntry> phrases) {
        if (phrases == null || phrases.size == 0) {
            cachedBoxWidth = 0f;
            cachedBoxHeight = LINE_HEIGHT * MAX_VISIBLE_LINES + (2 * DIALOGUE_BOX_PADDING);
            dimensionsCached = true;
            return;
        }
        
        float maxLineWidth = 0f;
        float maxWidth = viewportWidth * MAX_TEXT_WIDTH_RATIO;
        
        // Pour chaque phrase, wrapper le texte et trouver la largeur maximale
        for (com.widedot.calendar.data.PhraseEntry phraseEntry : phrases) {
            String phrase = phraseEntry.getText();
            String[] words = phrase.split(" ");
            StringBuilder currentLine = new StringBuilder();
            
            for (int i = 0; i < words.length; i++) {
                String word = words[i];
                String testLine = currentLine.length() == 0 ? word : currentLine + " " + word;
                
                layout.setText(font, testLine);
                float testWidth = layout.width;
                
                if (testWidth <= maxWidth) {
                    // Le mot tient sur la ligne
                    if (currentLine.length() > 0) {
                        currentLine.append(" ");
                    }
                    currentLine.append(word);
                } else {
                    // Le mot ne tient pas, nouvelle ligne
                    if (currentLine.length() > 0) {
                        // Vérifier la largeur de cette ligne
                        layout.setText(font, currentLine.toString());
                        if (layout.width > maxLineWidth) {
                            maxLineWidth = layout.width;
                        }
                        currentLine = new StringBuilder(word);
                    } else {
                        // Mot trop long, le forcer sur la ligne
                        layout.setText(font, word);
                        if (layout.width > maxLineWidth) {
                            maxLineWidth = layout.width;
                        }
                        currentLine = new StringBuilder();
                    }
                }
            }
            
            // Vérifier la dernière ligne
            if (currentLine.length() > 0) {
                layout.setText(font, currentLine.toString());
                if (layout.width > maxLineWidth) {
                    maxLineWidth = layout.width;
                }
            }
        }
        
        // Calculer les dimensions finales
        cachedBoxWidth = maxLineWidth + (2 * DIALOGUE_BOX_PADDING) + TRIANGLE_SIZE;
        // La hauteur est pour MAX_VISIBLE_LINES lignes visibles
        cachedBoxHeight = LINE_HEIGHT * MAX_VISIBLE_LINES + (2 * DIALOGUE_BOX_PADDING);
        dimensionsCached = true;
    }
    
    /**
     * Obtient la largeur du personnage (utilise la valeur mise en cache)
     */
    private float getCharacterWidth() {
        if (characterPositionCached) {
            return cachedCharacterWidth;
        }
        if (character == null) return CHARACTER_SIZE;
        
        float[] dimensions = character.calculateDimensions();
        return dimensions[0];
    }
    
    /**
     * Passe à la phrase suivante
     */
    public void nextPhrase() {
        if (!isVisible || currentPhrases == null) return;
        
        // Si la phrase actuelle a une question et que le callback n'a pas encore été appelé,
        // ne pas avancer pour éviter de "louper" l'affichage des clés
        if (isCurrentPhraseCompleteWithQuestion() && questionCallback != null && !questionCallbackCalled) {
            Gdx.app.log("DialogueBox", "nextPhrase() blocked - waiting for question callback");
            return;
        }
        
        // Si le texte n'est pas complètement affiché, afficher jusqu'à MAX_VISIBLE_LINES lignes visibles
        if (currentPhrases.get(currentPhraseIndex).getText().length() > visibleCharacters) {
            // Mettre à jour currentLineIndex pour savoir où on en est
            updateCurrentLine();
            
            // Trouver la première ligne de la phrase actuelle
            int firstLineOfPhrase = -1;
            for (int i = 0; i < allLines.size; i++) {
                if (linePhraseIndices.get(i) == currentPhraseIndex) {
                    firstLineOfPhrase = i;
                    break;
                }
            }
            
            if (firstLineOfPhrase < 0) {
                visibleCharacters = currentPhrases.get(currentPhraseIndex).getText().length();
                updateCurrentLine();
                typewriterStarted = false;
                typewriterStartTimer = 0f;
                return;
            }
            
            // Calculer combien de lignes de la phrase actuelle sont complètement affichées dans la zone visible
            // (une ligne est complète si visibleCharacters dépasse la fin de cette ligne)
            int completeLinesCount = 0;
            for (int i = firstVisibleLineIndex; i < allLines.size && i < firstVisibleLineIndex + MAX_VISIBLE_LINES; i++) {
                // Ne compter que les lignes de la phrase actuelle
                if (linePhraseIndices.get(i) == currentPhraseIndex) {
                    int lineStart = lineCharOffsets.get(i);
                    int lineLength = allLines.get(i).length();
                    if (visibleCharacters >= lineStart + lineLength) {
                        completeLinesCount++;
                    } else {
                        break; // On a atteint une ligne incomplète
                    }
                }
            }
            
            if (completeLinesCount < MAX_VISIBLE_LINES) {
                // On a moins de MAX_VISIBLE_LINES lignes complètes, afficher jusqu'à MAX_VISIBLE_LINES
                // Trouver la MAX_VISIBLE_LINES-ième ligne de la phrase actuelle dans la zone visible
                int targetLineIndex = -1;
                int count = 0;
                for (int i = firstVisibleLineIndex; i < allLines.size && i < firstVisibleLineIndex + MAX_VISIBLE_LINES && count < MAX_VISIBLE_LINES; i++) {
                    if (linePhraseIndices.get(i) == currentPhraseIndex) {
                        count++;
                        if (count == MAX_VISIBLE_LINES) {
                            targetLineIndex = i;
                            break;
                        }
                    }
                }
                
                // Si on n'a pas trouvé MAX_VISIBLE_LINES lignes, prendre la dernière ligne de la phrase
                if (targetLineIndex < 0) {
                    for (int i = allLines.size - 1; i >= 0; i--) {
                        if (linePhraseIndices.get(i) == currentPhraseIndex) {
                            targetLineIndex = i;
                            break;
                        }
                    }
                }
                
                if (targetLineIndex >= 0 && targetLineIndex < allLines.size) {
                    // Calculer le nombre de caractères jusqu'à la fin de cette ligne
                    int lineStart = lineCharOffsets.get(targetLineIndex);
                    int lineLength = allLines.get(targetLineIndex).length();
                    visibleCharacters = lineStart + lineLength;
                    
                    // Mettre à jour la ligne actuelle
                    currentLineIndex = targetLineIndex;
                    
                    // Vérifier s'il faut déclencher un scroll
                    checkAndTriggerScroll();
                }
            } else {
                // On a déjà MAX_VISIBLE_LINES lignes complètes visibles
                // Vérifier s'il reste des lignes à afficher dans la phrase
                int lastLineOfPhrase = -1;
                for (int i = allLines.size - 1; i >= 0; i--) {
                    if (linePhraseIndices.get(i) == currentPhraseIndex) {
                        lastLineOfPhrase = i;
                        break;
                    }
                }
                
                if (lastLineOfPhrase >= 0 && lastLineOfPhrase > currentLineIndex) {
                    // Il reste des lignes à afficher, déclencher le scroll si pas déjà en cours
                    if (!isScrolling) {
                        isScrolling = true;
                        scrollProgress = 0f;
                    }
                } else {
                    // On est à la fin de la phrase, afficher tout le reste
                    visibleCharacters = currentPhrases.get(currentPhraseIndex).getText().length();
                    updateCurrentLine();
                    typewriterStarted = false;
                    typewriterStartTimer = 0f;
                }
            }
            return;
        }
        
        // Si on est en train de purger, ne pas avancer
        if (isPurgingLines || isScrolling) {
            return;
        }
        
        currentPhraseIndex++;
        visibleCharacters = 0;
        lastVisibleCharacters = 0;
        typewriterTimer = 0f;
        typewriterStartTimer = 0f;
        typewriterStarted = false;
        typewriterWasPaused = false;
        questionCallbackCalled = false; // Réinitialiser pour la nouvelle phrase
       
        // Vérifier s'il y a des lignes visibles à purger avant d'afficher la nouvelle phrase
        if (currentPhraseIndex < currentPhrases.size && allLines.size > 0) {
            // Il y a des lignes à purger, déclencher la purge
            isPurgingLines = true;
            isScrolling = true;
            scrollProgress = 0f;
        } else if (currentPhraseIndex < currentPhrases.size) {
            // Pas de lignes à purger, wrapper directement la nouvelle phrase
            wrapCurrentPhraseToLines();
        }
        
        if (currentPhraseIndex >= currentPhrases.size) {
            // Fin de la liste de phrases actuelle - masquer la boîte
            dialogueFinished = true;
            
            // Masquer la boîte (réinitialisera l'animation si nécessaire)
            setDialogueVisible(false);
            
            // Si loop est false, sortir du mode conversation (personnage disparaît)
            // SAUF si on a explicitement forcé la visibilité via setKeepCharacterVisible()
            // (pour les transitions entre séquences comme victory -> anecdotes)
            if (!shouldLoop) {
                // Vérifier si la visibilité a été forcée (pour les transitions)
                // Si hasConversation est true mais qu'on n'a pas forcé la visibilité, la désactiver
                // On utilise un flag interne pour savoir si la visibilité a été forcée
                if (!keepCharacterVisibleForced) {
                    hasConversation = false;
                }
            }
            
            // S'assurer que l'animation est réinitialisée
            if (animationController != null) {
                animationController.onConversationEnd();
            }
        }
    }
    
    /**
     * Gère un clic sur l'écran
     * @param x Coordonnée X du clic
     * @param y Coordonnée Y du clic
     * @return true si le clic a été géré
     */
    public boolean handleClick(float x, float y) {
        // Si la phrase actuelle a une question et que le callback n'a pas encore été appelé,
        // bloquer les clics pour éviter d'avancer le dialogue avant que les clés ne soient affichées
        if (isCurrentPhraseCompleteWithQuestion() && questionCallback != null && !questionCallbackCalled) {
            Gdx.app.log("DialogueBox", "Blocking click - waiting for question callback to be called");
            return true; // Bloquer le clic mais indiquer qu'il a été "géré" pour éviter qu'il soit propagé
        }
        
        // Vérifier d'abord si le clic est sur le personnage
        if (hasConversation && character != null && characterBounds.contains(x, y)) {
            if (isVisible) {
                // La boîte est ouverte : passer à la phrase suivante
                // Reprendre l'animation si elle était arrêtée
                if (animationController != null) {
                    animationController.onPhraseResume();
                }
                nextPhrase();
                return true;
            }
            // La boîte est fermée : les séquences sont gérées par DialogueManager
            // Ne pas gérer le clic ici, laisser DialogueManager le gérer
            return false;
        }
        
        // Si la boîte n'est pas visible, ne pas gérer les autres clics
        if (!isVisible) return false;
        
        // Vérifier si le clic est sur un bouton (via le handler)
        if (buttonClickHandler != null && buttonClickHandler.isButtonClicked(x, y)) {
            return false;
        }
        
        // Clic ailleurs dans la boîte : passer à la phrase suivante
        // Reprendre l'animation si elle était arrêtée (même comportement que clic sur personnage)
        if (animationController != null) {
            animationController.onPhraseResume();
        }
        nextPhrase();
        return true;
    }
    
    /**
     * Met à jour le dialogue
     * @param delta Temps écoulé depuis la dernière frame
     */
    public void update(float delta) {
        // Mettre à jour le personnage
        if (character != null) {
            character.update(delta);
        }
        
        // Mettre à jour le contrôleur d'animation
        if (animationController != null) {
            animationController.update(delta);
        }
        
        // Effet machine à écrire : afficher les caractères progressivement
        // Ne pas démarrer pendant la purge
        if (isVisible && !isPurgingLines && currentPhrases != null && currentPhraseIndex < currentPhrases.size) {
            com.widedot.calendar.data.PhraseEntry currentPhraseEntry = currentPhrases.get(currentPhraseIndex);
            String currentPhrase = currentPhraseEntry.getText();
            
            // Ne pas vérifier la question ici - attendre que la phrase soit complètement terminée
            // La vérification se fait dans le bloc else if ci-dessous quand typewriterIsPaused == true
            
            // Attendre le délai avant de commencer l'animation
            if (!typewriterStarted) {
                typewriterStartTimer += delta;
                if (typewriterStartTimer >= TYPEWRITER_START_DELAY) {
                    typewriterStarted = true;
                    // Quand le typewriter démarre, reprendre l'animation si elle était en pause
                    if (animationController != null && typewriterWasPaused) {
                        animationController.onPhraseResume();
                    }
                }
            }
            
            // Détecter si le typewriter était en pause et reprend maintenant
            boolean typewriterIsPaused = false;
            boolean typewriterIsTyping = false;
            
            // Détecter la reprise du typewriter AVANT de traiter le typewriter
            // La reprise est détectée quand le typewriter est actif maintenant et qu'il était en pause
            boolean typewriterJustResumed = false;
            if (typewriterStarted && visibleCharacters < currentPhrase.length() && !isScrolling && !hasReachedMaxVisibleLines()) {
                // Le typewriter peut reprendre (conditions remplies)
                if (typewriterWasPaused) {
                    // Le typewriter reprend après une pause
                    typewriterJustResumed = true;
                    if (animationController != null) {
                        animationController.onPhraseResume();
                    }
                }
            }
            
            // Afficher les caractères si l'animation a commencé
            // S'arrêter après MAX_VISIBLE_LINES lignes complètes même si la phrase n'est pas terminée
            // Ne pas s'arrêter pendant le scroll (on continue après le scroll)
            if (typewriterStarted && visibleCharacters < currentPhrase.length() && !isScrolling) {
                // Vérifier si on a atteint MAX_VISIBLE_LINES lignes complètes AVANT d'incrémenter
                if (hasReachedMaxVisibleLines()) {
                    // Arrêter le typewriter, attendre un clic pour continuer
                    typewriterIsPaused = true;
                    if (animationController != null) {
                        animationController.onWaitingForClick();
                    }
                } else {
                    // Le typewriter est actif
                    typewriterIsTyping = true;
                    typewriterTimer += delta;
                    if (typewriterTimer >= TYPEWRITER_SPEED) {
                        visibleCharacters++;
                        typewriterTimer = 0f;
                        
                        // Mettre à jour la ligne actuelle en fonction des caractères visibles
                        updateCurrentLine();
                        
                        // Vérifier si on a atteint MAX_VISIBLE_LINES lignes complètes après l'incrémentation
                        if (hasReachedMaxVisibleLines()) {
                            // Arrêter le typewriter, attendre un clic pour continuer
                            typewriterIsPaused = true;
                            if (animationController != null) {
                                animationController.onWaitingForClick();
                            }
                        } else {
                            // Vérifier si on doit scroller
                            checkAndTriggerScroll();
                            
                            // Gérer l'animation pendant la frappe
                            // isWaitingForClick sera déjà false si onPhraseResume() a été appelé plus tôt
                            if (animationController != null) {
                                animationController.onPhraseTyping();
                            }
                        }
                    }
                }
            } else if (typewriterStarted && visibleCharacters >= currentPhrase.length() && !isScrolling) {
                // La phrase est terminée, arrêter l'animation
                typewriterIsPaused = true;
                
                // Vérifier si la phrase actuelle a une question et est complètement affichée
                // IMPORTANT: Vérifier UNIQUEMENT quand la phrase est complètement terminée (typewriterIsPaused == true)
                // et que tous les caractères sont affichés (visibleCharacters >= phraseText.length())
                if (isCurrentPhraseCompleteWithQuestion() && questionCallback != null && !questionCallbackCalled && typewriterIsPaused) {
                    String questionName = getCurrentQuestionName();
                    if (questionName != null && !questionName.isEmpty()) {
                        Gdx.app.log("DialogueBox", "Question detected in typewriter end: " + questionName + ", visibleChars: " + visibleCharacters + ", phraseLength: " + currentPhrase.length());
                        Gdx.app.log("DialogueBox", "Calling questionCallback.onQuestionDetected()");
                        questionCallback.onQuestionDetected(questionName);
                        questionCallbackCalled = true; // Éviter les appels multiples
                        Gdx.app.log("DialogueBox", "questionCallback.onQuestionDetected() called, questionCallbackCalled=" + questionCallbackCalled);
                    }
                }
                
                if (animationController != null) {
                    // Vérifier si c'est la dernière phrase de la conversation actuelle (victoire ou anecdote)
                    // Si oui, jouer "talk start" en reverse pour arrêter de parler (AVANT de mettre en pause)
                    if (!hasMorePhrases()) {
                        animationController.onLastPhraseReached();
                    } else {
                        // Ce n'est pas la dernière phrase, mettre en pause normalement
                        animationController.onWaitingForClick();
                    }
                }
            }
            
            // Mettre à jour l'état pour la prochaine frame
            typewriterWasPaused = typewriterIsPaused;
            lastVisibleCharacters = visibleCharacters;
        }
        
        // Animer le scroll
        if (isScrolling) {
            scrollProgress += delta / SCROLL_DURATION;
            
            if (scrollProgress >= 1.0f) {
                scrollProgress = 1.0f;
                isScrolling = false;
                
                // Supprimer la ligne qui a fait son fade out
                if (firstVisibleLineIndex >= 0 && firstVisibleLineIndex < allLines.size) {
                    int lineToRemove = firstVisibleLineIndex;
                    allLines.removeIndex(lineToRemove);
                    linePhraseIndices.removeIndex(lineToRemove);
                    lineCharOffsets.removeIndex(lineToRemove);
                    
                    // Ajuster currentLineIndex si nécessaire (les indices suivants sont décalés de -1)
                    if (currentLineIndex > lineToRemove) {
                        currentLineIndex--;
                    }
                    // firstVisibleLineIndex reste le même car la ligne suivante prend la place
                    // Mais on doit vérifier s'il faut continuer à scroller
                }
                
                scrollOffset = 0f;
                topLineFadeAlpha = 1.0f;
                
                // Si on est en mode purge, continuer à purger tant qu'il y a des lignes visibles
                if (isPurgingLines) {
                    if (allLines.size > 0 && firstVisibleLineIndex < allLines.size) {
                        // Il reste des lignes à purger, continuer le scroll
                        isScrolling = true;
                        scrollProgress = 0f;
                    } else {
                        // Toutes les lignes ont été purgées, commencer la nouvelle phrase
                        isPurgingLines = false;
                        isScrolling = false;
                        if (currentPhraseIndex < currentPhrases.size) {
                            wrapCurrentPhraseToLines();
                        }
                    }
                } else {
                    // Mode normal : vérifier s'il faut continuer à scroller pour afficher les lignes suivantes
                    // On continue si : il y a plus de lignes que le maximum visible ET il reste des lignes après la zone visible
                    int visibleLineCount = currentLineIndex - firstVisibleLineIndex + 1;
                    int lastVisibleLineIndex = firstVisibleLineIndex + MAX_VISIBLE_LINES - 1;
                    boolean hasMoreLines = allLines.size > lastVisibleLineIndex + 1;
                    
                    if (visibleLineCount > MAX_VISIBLE_LINES && hasMoreLines) {
                        // Il y a encore des lignes à afficher, continuer le scroll
                        isScrolling = true;
                        scrollProgress = 0f;
                    }
                }
            } else {
                // Calculer les valeurs d'animation
                scrollOffset = scrollProgress * LINE_HEIGHT; // Monte progressivement
                topLineFadeAlpha = 1.0f - scrollProgress; // Fade out progressif
            }
        }
    }
    
    /**
     * Vérifie si on a atteint MAX_VISIBLE_LINES lignes complètes de la phrase actuelle dans la zone visible
     * @return true si on a atteint MAX_VISIBLE_LINES lignes complètes dans la zone visible ET qu'il n'y a pas de ligne incomplète
     */
    private boolean hasReachedMaxVisibleLines() {
        if (currentPhrases == null || currentPhraseIndex >= currentPhrases.size) {
            return false;
        }
        
        // Compter combien de lignes complètes de la phrase actuelle sont visibles depuis firstVisibleLineIndex
        int completeLinesCount = 0;
        boolean hasIncompleteLine = false;
        
        for (int i = firstVisibleLineIndex; i < allLines.size && i < firstVisibleLineIndex + MAX_VISIBLE_LINES; i++) {
            // Ne compter que les lignes de la phrase actuelle
            if (linePhraseIndices.get(i) == currentPhraseIndex) {
                int lineStart = lineCharOffsets.get(i);
                int lineLength = allLines.get(i).length();
                if (visibleCharacters >= lineStart + lineLength) {
                    completeLinesCount++;
                } else {
                    // On a atteint une ligne incomplète
                    hasIncompleteLine = true;
                    break;
                }
            }
        }
        
        // On s'arrête seulement si on a MAX_VISIBLE_LINES lignes complètes ET qu'il n'y a pas de ligne incomplète
        // ET qu'on n'est pas en train de scroller (après le scroll, on continue)
        if (isScrolling) {
            return false; // Ne pas bloquer pendant le scroll
        }
        
        return completeLinesCount >= MAX_VISIBLE_LINES && !hasIncompleteLine;
    }
    
    /**
     * Met à jour la ligne actuellement affichée en fonction des caractères visibles
     */
    private void updateCurrentLine() {
        // Trouver dans quelle ligne de la phrase actuelle on est
        for (int i = 0; i < allLines.size; i++) {
            // Ne considérer que les lignes de la phrase actuelle
            if (linePhraseIndices.get(i) != currentPhraseIndex) {
                continue;
            }
            
            int lineStart = lineCharOffsets.get(i);
            int lineEnd = lineStart + allLines.get(i).length();
            
            if (visibleCharacters >= lineStart && visibleCharacters <= lineEnd) {
                currentLineIndex = i;
                break;
            }
        }
    }
    
    /**
     * Vérifie si on doit déclencher un scroll
     */
    private void checkAndTriggerScroll() {
        int visibleLineCount = currentLineIndex - firstVisibleLineIndex + 1;
        
        if (visibleLineCount > MAX_VISIBLE_LINES && !isScrolling) {
            // Déclencher le scroll
            isScrolling = true;
            scrollProgress = 0f;
        }
    }
    
    /**
     * Vérifie si on est en attente d'un clic (typewriter en pause)
     * @return true si on attend un clic pour continuer
     */
    public boolean isWaitingForClick() {
        if (currentPhrases == null || currentPhraseIndex >= currentPhrases.size) {
            return false;
        }
        
        // On n'est pas en attente si on est en train de scroller ou de purger
        if (isScrolling || isPurgingLines) {
            return false;
        }
        
        // On est en attente si on a atteint MAX_VISIBLE_LINES (on attend un clic pour continuer)
        if (hasReachedMaxVisibleLines()) {
            return true;
        }
        
        // On est en attente si on a fini d'afficher la phrase actuelle
        String currentPhrase = currentPhrases.get(currentPhraseIndex).getText();
        int totalChars = currentPhrase.length();
        if (visibleCharacters >= totalChars) {
            return true; // On a fini la phrase, on attend un clic pour passer à la suivante
        }
        
        return false;
    }
    
    /**
     * Vérifie si toutes les phrases ont été affichées
     * @return true si toutes les phrases ont été affichées
     */
    public boolean areAllPhrasesDisplayed() {
        if (currentPhrases == null || currentPhrases.size == 0) {
            return true;
        }
        
        // Vérifier si on est sur la dernière phrase et qu'elle est complètement affichée
        if (currentPhraseIndex == currentPhrases.size - 1) {
            String lastPhrase = currentPhrases.get(currentPhraseIndex).getText();
            return visibleCharacters >= lastPhrase.length();
        }
        
        return false;
    }
    
    /**
     * Vérifie si le dialogue est terminé (toutes les phrases affichées et dialogue fermé)
     * @return true si le dialogue est terminé
     */
    public boolean isDialogueFinished() {
        return dialogueFinished;
    }
    
    /**
     * Vérifie s'il reste des phrases à afficher dans la conversation courante
     * @return true s'il reste des phrases à afficher
     */
    private boolean hasMorePhrases() {
        if (currentPhrases == null || currentPhrases.size == 0) {
            return false;
        }
        
        // Il reste des phrases si on n'est pas sur la dernière phrase
        // OU si on est sur la dernière phrase mais qu'il reste du texte à afficher
        if (currentPhraseIndex < currentPhrases.size - 1) {
            return true; // Il reste au moins une phrase après la phrase actuelle
        }
        
        // On est sur la dernière phrase, vérifier si on a fini de l'afficher
        if (currentPhraseIndex == currentPhrases.size - 1) {
            String lastPhrase = currentPhrases.get(currentPhraseIndex).getText();
            int totalChars = lastPhrase.length();
            // Il reste du texte si on n'a pas affiché tous les caractères
            // ET qu'on n'est pas en train de purger les lignes
            return visibleCharacters < totalChars && !isPurgingLines;
        }
        
        return false;
    }
    
    /**
     * Vérifie si la phrase actuelle a une question associée
     * @return Le nom de la question ou null si pas de question
     */
    public String getCurrentQuestionName() {
        if (currentPhrases == null || currentPhraseIndex < 0 || currentPhraseIndex >= currentPhrases.size) {
            return null;
        }
        return currentPhrases.get(currentPhraseIndex).getQuestionName();
    }
    
    /**
     * Vérifie si la phrase actuelle est complètement affichée et a une question
     * @return true si la phrase est complète et a une question
     */
    public boolean isCurrentPhraseCompleteWithQuestion() {
        if (currentPhrases == null || currentPhraseIndex < 0 || currentPhraseIndex >= currentPhrases.size) {
            return false;
        }
        com.widedot.calendar.data.PhraseEntry phrase = currentPhrases.get(currentPhraseIndex);
        if (!phrase.hasQuestion()) {
            return false;
        }
        String phraseText = phrase.getText();
        // S'assurer que le texte est complètement affiché
        // Note: La vérification que le typewriter est en pause se fait dans le bloc else if de update()
        boolean isComplete = visibleCharacters >= phraseText.length() && !isPurgingLines;
        return isComplete;
    }
    
    /**
     * Définit le callback pour les questions détectées
     */
    public void setQuestionCallback(QuestionCallback callback) {
        Gdx.app.log("DialogueBox", "setQuestionCallback called, callback: " + (callback != null));
        this.questionCallback = callback;
        // Si la phrase est déjà complète avec une question et que le callback vient d'être configuré,
        // l'appeler immédiatement (cas où le callback est configuré après que la phrase soit devenue complète)
        if (callback != null && isCurrentPhraseCompleteWithQuestion() && !questionCallbackCalled) {
            String questionName = getCurrentQuestionName();
            if (questionName != null && !questionName.isEmpty()) {
                Gdx.app.log("DialogueBox", "Question already complete when callback set, calling immediately: " + questionName);
                callback.onQuestionDetected(questionName);
                questionCallbackCalled = true;
            }
        } else if (callback != null && isCurrentPhraseCompleteWithQuestion() && questionCallbackCalled) {
            // Si le callback a déjà été appelé mais qu'on configure un nouveau callback,
            // réinitialiser le flag pour permettre un nouvel appel
            Gdx.app.log("DialogueBox", "Resetting questionCallbackCalled because new callback is set and phrase is complete");
            questionCallbackCalled = false;
            // Appeler immédiatement le nouveau callback
            String questionName = getCurrentQuestionName();
            if (questionName != null && !questionName.isEmpty()) {
                Gdx.app.log("DialogueBox", "Calling new callback immediately: " + questionName);
                callback.onQuestionDetected(questionName);
                questionCallbackCalled = true;
            }
        }
    }
    
    /**
     * Dessine le dialogue
     * @param batch Le SpriteBatch pour le rendu
     * @param viewport Le viewport actuel (pour la conversion des coordonnées)
     */
    public void draw(SpriteBatch batch, Viewport viewport) {
        // Dessiner la boîte de dialogue seulement si elle est visible
        if (isVisible && dimensionsCached && characterPositionCached) {
            // Utiliser les dimensions calculées une fois pour toute la conversation
            float boxWidth = cachedBoxWidth;
            float boxHeight = cachedBoxHeight;
            // Recalculer la position du personnage en tenant compte du scroll actuel
            // (la position peut changer si la caméra a bougé)
            float visibleLeft = 0f;
            float visibleRight = viewport.getWorldWidth();
            
            if (viewport.getCamera() != null) {
                float cameraX = viewport.getCamera().position.x;
                visibleLeft = cameraX - viewport.getWorldWidth() / 2f;
                visibleRight = cameraX + viewport.getWorldWidth() / 2f;
            }
            
            // Recalculer la position du personnage
            float currentCharacterX;
            if (characterPositionRight) {
                // Personnage à droite du viewport visible
                float actualSpriteWidth = cachedCharacterWidth;
                Sprite sprite = character != null ? character.getCurrentSprite() : null;
                if (sprite != null) {
                    actualSpriteWidth = sprite.getWidth() * sprite.getScaleX();
                }
                currentCharacterX = visibleRight - actualSpriteWidth - CHARACTER_PADDING;
            } else {
                // Personnage à gauche du viewport visible
                currentCharacterX = visibleLeft + CHARACTER_PADDING;
            }
            
            // Positionner la boîte de dialogue juste à côté du personnage
            float boxX;
            if (characterPositionRight) {
                // Personnage à droite, boîte à gauche du personnage
                boxX = currentCharacterX - boxWidth - DIALOGUE_BOX_PADDING;
                // S'assurer que la boîte ne dépasse pas du bord gauche du viewport visible
                if (boxX < visibleLeft) {
                    boxX = visibleLeft + DIALOGUE_BOX_PADDING;
                }
            } else {
                // Personnage à gauche, boîte à droite du personnage
                float actualSpriteWidth = cachedCharacterWidth;
                Sprite sprite = character != null ? character.getCurrentSprite() : null;
                if (sprite != null) {
                    actualSpriteWidth = sprite.getWidth() * sprite.getScaleX();
                }
                boxX = currentCharacterX + actualSpriteWidth + DIALOGUE_BOX_PADDING;
                // S'assurer que la boîte ne dépasse pas du bord droit du viewport visible
                if (boxX + boxWidth > visibleRight) {
                    boxX = visibleRight - boxWidth - DIALOGUE_BOX_PADDING;
                }
            }
            float boxY = cachedCharacterY + DIALOGUE_BOX_VERTICAL_PADDING;
            
            // Mettre à jour la position du personnage pour le rendu
            if (character != null) {
                character.setSpritePosition(currentCharacterX, cachedCharacterY);
            }
            
            // Sauvegarder la couleur
            Color oldColor = batch.getColor();
            
            // Dessiner le rectangle sombre en transparence (TOUJOURS à la même place)
            batch.setColor(0, 0, 0, BACKGROUND_ALPHA);
            batch.draw(backgroundTexture, boxX, boxY, boxWidth, boxHeight);
            batch.setColor(oldColor);
            
            // Dessiner le triangle indicateur s'il reste des phrases à afficher ET qu'on attend un clic
            if (hasMorePhrases() && isWaitingForClick()) {
                float triangleSize = TRIANGLE_SIZE;
                float triangleX = boxX + boxWidth - triangleSize - 5f;
                float triangleY = boxY - 10f;
                batch.setColor(Color.WHITE);
                batch.draw(triangleTexture, triangleX, triangleY, triangleSize, triangleSize);
                batch.setColor(oldColor);
            }
            
            // Activer le clipping pour limiter le texte au rectangle
            // DÉSACTIVÉ TEMPORAIREMENT
            batch.flush();
            // Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
            
            // Calculer les coordonnées glScissor en utilisant les dimensions réelles du viewport sur l'écran
            // Le rectangle est dessiné dans les coordonnées du monde (viewport)
            // glScissor utilise des coordonnées d'écran en pixels avec origine en bas à gauche
            // DÉSACTIVÉ TEMPORAIREMENT
            /*
            float viewportScreenX = viewport.getScreenX();
            float viewportScreenY = viewport.getScreenY();
            float viewportScreenWidth = viewport.getScreenWidth();
            float viewportScreenHeight = viewport.getScreenHeight();
            
            // Calculer le ratio de conversion entre les coordonnées du monde et les coordonnées d'écran
            float scaleX = viewportScreenWidth / viewport.getWorldWidth();
            float scaleY = viewportScreenHeight / viewport.getWorldHeight();
            
            // Convertir les coordonnées du monde (boxX, boxY) en coordonnées d'écran
            // boxX et boxY sont en coordonnées monde absolues (tenant compte du scroll)
            // Il faut les convertir en coordonnées relatives au viewport visible, puis en coordonnées d'écran
            // Le bord gauche visible du viewport est à visibleLeft (coordonnées monde)
            float boxXRelative = boxX - visibleLeft;
            // boxY est mesuré depuis le bas du viewport (origine LibGDX)
            // glScissor utilise aussi l'origine en bas à gauche de l'écran
            int scissorX = (int) (viewportScreenX + boxXRelative * scaleX);
            int scissorY = (int) (viewportScreenY + boxY * scaleY);
            int scissorWidth = (int) (boxWidth * scaleX);
            int scissorHeight = (int) (boxHeight * scaleY);
            
            Gdx.gl.glScissor(scissorX, scissorY, scissorWidth, scissorHeight);
            */
            
            // Dessiner les lignes avec scrolling
            // Le rectangle a une hauteur pour MAX_VISIBLE_LINES lignes visibles
            // Le texte doit être aligné en haut du rectangle (la ligne du haut est la plus haute)
            // baseY est la position de la ligne du bas (la dernière ligne visible)
            // boxHeight = LINE_HEIGHT * MAX_VISIBLE_LINES + (2 * DIALOGUE_BOX_PADDING)
            // La ligne du haut doit être à : boxY + boxHeight - DIALOGUE_BOX_PADDING - LINE_HEIGHT
            // Avec y = baseY + (MAX_VISIBLE_LINES - 1 - lineOffset) * LINE_HEIGHT, pour lineOffset = 0 :
            //   topLineY = baseY + (MAX_VISIBLE_LINES - 1) * LINE_HEIGHT
            //   Donc : baseY = topLineY - (MAX_VISIBLE_LINES - 1) * LINE_HEIGHT
            //   Simplifié : baseY = boxY + boxHeight - DIALOGUE_BOX_PADDING - MAX_VISIBLE_LINES * LINE_HEIGHT
            //   Avec boxHeight = LINE_HEIGHT * MAX_VISIBLE_LINES + 2 * DIALOGUE_BOX_PADDING :
            //   baseY = boxY + DIALOGUE_BOX_PADDING
            // Mais si le texte est une ligne trop bas, on doit augmenter baseY de LINE_HEIGHT
            float baseY = boxY + DIALOGUE_BOX_PADDING + LINE_HEIGHT; // Ligne du bas
            ShaderProgram originalShader = batch.getShader();
            batch.setShader(CarlitoFontManager.getShader());
            
            // Ligne qui sort (si en scroll) - dessinée avec fade out (ligne du haut)
            if (isScrolling && firstVisibleLineIndex >= 0 && firstVisibleLineIndex < allLines.size) {
                String line0 = getVisibleTextForLine(firstVisibleLineIndex);
                float y0 = baseY + (MAX_VISIBLE_LINES - 1) * LINE_HEIGHT + scrollOffset; // Ligne du haut
                font.setColor(1, 1, 1, topLineFadeAlpha);
                font.draw(batch, line0, boxX + DIALOGUE_BOX_PADDING, y0);
            }
            
            // Dessiner les lignes visibles (de 0 à MAX_VISIBLE_LINES - 1)
            for (int lineOffset = 0; lineOffset < MAX_VISIBLE_LINES; lineOffset++) {
                int lineIndex = firstVisibleLineIndex + lineOffset;
                
                // Ignorer la première ligne si on est en scroll (déjà dessinée avec fade out)
                if (isScrolling && lineOffset == 0) {
                    continue;
                }
                
                if (lineIndex < allLines.size) {
                    String lineText = getVisibleTextForLine(lineIndex);
                    // Calculer la position Y : la ligne 0 est en haut, la ligne MAX_VISIBLE_LINES-1 est en bas
                    float y = baseY + (MAX_VISIBLE_LINES - 1 - lineOffset) * LINE_HEIGHT + scrollOffset;
                    font.setColor(1, 1, 1, 1.0f);
                    font.draw(batch, lineText, boxX + DIALOGUE_BOX_PADDING, y);
                }
            }
            
            // Ligne qui entre si scroll - nouvelle ligne qui monte depuis le bas
            if (isScrolling && firstVisibleLineIndex + MAX_VISIBLE_LINES < allLines.size) {
                String lineEntering = getVisibleTextForLine(firstVisibleLineIndex + MAX_VISIBLE_LINES);
                float yEntering = baseY - LINE_HEIGHT + scrollOffset; // Ligne qui monte depuis le bas
                font.setColor(1, 1, 1, 1.0f);
                font.draw(batch, lineEntering, boxX + DIALOGUE_BOX_PADDING, yEntering);
            }
            
            batch.setShader(originalShader);
            
            // Désactiver le clipping après avoir dessiné le texte
            // DÉSACTIVÉ TEMPORAIREMENT
            batch.flush();
            // Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        }
        
        // Dessiner le personnage en bas à gauche (toujours visible s'il y a une conversation, AU-DESSUS du dialogue)
        // La position a déjà été mise à jour dans la section de dessin de la boîte de dialogue
        if (hasConversation && character != null && characterPositionCached) {
            // Obtenir le sprite actuel (gère automatiquement offsets et dimensions originales)
            Sprite sprite = character.getCurrentSprite();
            if (sprite != null) {
                // Si la boîte de dialogue n'est pas visible, recalculer la position du personnage
                if (!isVisible) {
                    float visibleLeft = 0f;
                    float visibleRight = viewport.getWorldWidth();
                    
                    if (viewport.getCamera() != null) {
                        float cameraX = viewport.getCamera().position.x;
                        visibleLeft = cameraX - viewport.getWorldWidth() / 2f;
                        visibleRight = cameraX + viewport.getWorldWidth() / 2f;
                    }
                    
                    float currentCharacterX;
                    if (characterPositionRight) {
                        float actualSpriteWidth = cachedCharacterWidth;
                        if (sprite != null) {
                            actualSpriteWidth = sprite.getWidth() * sprite.getScaleX();
                        }
                        currentCharacterX = visibleRight - actualSpriteWidth - CHARACTER_PADDING;
                    } else {
                        currentCharacterX = visibleLeft + CHARACTER_PADDING;
                    }
                    character.setSpritePosition(currentCharacterX, cachedCharacterY);
                }
                
                // Dessiner le sprite (gère automatiquement les offsets)
                batch.setColor(Color.WHITE);
                sprite.draw(batch);
            }
        }
    }
    
    /**
     * Obtient le texte visible pour une ligne donnée (avec effet machine à écrire)
     */
    private String getVisibleTextForLine(int lineIndex) {
        if (lineIndex >= allLines.size) {
            return "";
        }
        
        String fullLine = allLines.get(lineIndex);
        int linePhraseIndex = linePhraseIndices.get(lineIndex);
        
        // Si la ligne appartient à une phrase précédente, elle est complète
        if (linePhraseIndex < currentPhraseIndex) {
            return fullLine;
        }
        
        // Si la ligne appartient à une phrase future, ne pas l'afficher
        if (linePhraseIndex > currentPhraseIndex) {
            return "";
        }
        
        // La ligne appartient à la phrase actuelle
        // Si la ligne est après la ligne actuelle, ne pas l'afficher du tout
        if (lineIndex > currentLineIndex) {
            return "";
        }
        
        // Si la ligne est avant la ligne actuelle dans la phrase, elle est complètement tapée
        if (lineIndex < currentLineIndex) {
            return fullLine;
        }
        
        // C'est la ligne en cours : appliquer l'effet machine à écrire
        int lineStart = lineCharOffsets.get(lineIndex);
        int charsInLine = visibleCharacters - lineStart;
        
        if (charsInLine <= 0) {
            return "";
        }
        
        return fullLine.substring(0, Math.min(charsInLine, fullLine.length()));
    }
    
    /**
     * Définit le handler pour les clics sur les boutons
     * @param handler Le handler
     */
    public void setButtonClickHandler(ButtonClickHandler handler) {
        this.buttonClickHandler = handler;
    }
    
    /**
     * Définit la visibilité de la boîte de dialogue
     * Réinitialise l'animation à l'état idle si on ferme la boîte
     */
    private void setDialogueVisible(boolean visible) {
        boolean wasVisible = isVisible;
        isVisible = visible;
        
        // Si on ferme la boîte et qu'elle était visible (et qu'on a un contrôleur), réinitialiser l'animation
        if (wasVisible && !visible && animationController != null && hasConversation) {
            animationController.resetToIdle();
        }
    }
    
    /**
     * Vérifie si le dialogue est visible
     * @return true si visible
     */
    public boolean isVisible() {
        return isVisible;
    }
    
    /**
     * Vérifie s'il y a une conversation active (personnage toujours visible)
     * @return true s'il y a une conversation
     */
    public boolean hasConversation() {
        return hasConversation;
    }
    
    /**
     * Force la visibilité du personnage (pour les transitions entre séquences)
     * @param visible true pour garder le personnage visible même après la fin du dialogue
     */
    public void setKeepCharacterVisible(boolean visible) {
        keepCharacterVisibleForced = visible;
        if (visible) {
            // Forcer la visibilité même si elle avait été désactivée précédemment
            hasConversation = true;
        } else if (!shouldLoop) {
            // Ne désactiver que si loop est false et que la visibilité n'a pas été forcée
            hasConversation = false;
        }
    }
    
    /**
     * Force l'affichage immédiat (pour les jeux déjà résolus)
     */
    public void showImmediately() {
        // Pas de délai dans le nouveau système, la méthode est conservée pour compatibilité
        // Vérifier si une phrase avec question est déjà complète et appeler le callback si nécessaire
        if (isVisible && currentPhrases != null && currentPhraseIndex < currentPhrases.size) {
            if (isCurrentPhraseCompleteWithQuestion() && questionCallback != null && !questionCallbackCalled) {
                String questionName = getCurrentQuestionName();
                if (questionName != null && !questionName.isEmpty()) {
                    Gdx.app.log("DialogueBox", "Question detected in showImmediately: " + questionName);
                    questionCallback.onQuestionDetected(questionName);
                    questionCallbackCalled = true;
                }
            }
        }
    }
    
    /**
     * Obtient les bounds du personnage pour la détection de clic
     */
    /**
     * Obtient les bounds de la boîte de dialogue (pour positionner les icônes)
     */
    public Rectangle getBounds() {
        if (!isVisible || !dimensionsCached) {
            return null;
        }
        
        // Calculer la position de la boîte (même logique que dans draw())
        float visibleLeft = 0f;
        float visibleRight = viewport.getWorldWidth();
        
        if (viewport.getCamera() != null) {
            float cameraX = viewport.getCamera().position.x;
            visibleLeft = cameraX - viewport.getWorldWidth() / 2f;
            visibleRight = cameraX + viewport.getWorldWidth() / 2f;
        }
        
        float currentCharacterX;
        if (characterPositionRight) {
            float actualSpriteWidth = cachedCharacterWidth;
            Sprite sprite = character != null ? character.getCurrentSprite() : null;
            if (sprite != null) {
                actualSpriteWidth = sprite.getWidth() * sprite.getScaleX();
            }
            currentCharacterX = visibleRight - actualSpriteWidth - CHARACTER_PADDING;
        } else {
            currentCharacterX = visibleLeft + CHARACTER_PADDING;
        }
        
        float boxWidth = cachedBoxWidth;
        float boxHeight = cachedBoxHeight;
        float boxX;
        if (characterPositionRight) {
            boxX = currentCharacterX - boxWidth - DIALOGUE_BOX_PADDING;
            if (boxX < visibleLeft) {
                boxX = visibleLeft + DIALOGUE_BOX_PADDING;
            }
        } else {
            float actualSpriteWidth = cachedCharacterWidth;
            Sprite sprite = character != null ? character.getCurrentSprite() : null;
            if (sprite != null) {
                actualSpriteWidth = sprite.getWidth() * sprite.getScaleX();
            }
            boxX = currentCharacterX + actualSpriteWidth + DIALOGUE_BOX_PADDING;
            if (boxX + boxWidth > visibleRight) {
                boxX = visibleRight - boxWidth - DIALOGUE_BOX_PADDING;
            }
        }
        float boxY = cachedCharacterY + DIALOGUE_BOX_VERTICAL_PADDING;
        
        return new Rectangle(boxX, boxY, boxWidth, boxHeight);
    }
    
    public Rectangle getCharacterBounds() {
        return characterBounds;
    }
    
    /**
     * Libère les ressources
     * Note: Le personnage n'est PAS disposé ici car il est partagé via le cache de DialogueManager
     */
    public void dispose() {
        // Le personnage est partagé via le cache de DialogueManager, ne pas le disposer
        // character.dispose() n'est pas appelé pour éviter de vider les animations
        character = null;
    }
    
    /**
     * Libère les ressources statiques
     */
    public static void disposeStaticResources() {
        if (backgroundTexture != null) {
            backgroundTexture.dispose();
            backgroundTexture = null;
        }
        if (triangleTexture != null) {
            triangleTexture.dispose();
            triangleTexture = null;
        }
    }
    
    
    /**
     * Contrôleur d'animation pour gérer les animations du personnage selon le contexte
     * Utilise AnimationConfig pour être générique
     */
    private class AnimationController {
        private DialogueCharacter character;
        private com.widedot.calendar.data.AnimationConfig animationConfig;
        private boolean startAnimationPlayed; // Animation de start terminée
        private int currentLoopAnimationIndex; // Index de l'animation de loop actuelle
        private String lastLoopAnimation;
        private boolean isWaitingForClick; // Flag pour indiquer qu'on attend un clic
        private boolean endAnimationPlayed; // Flag pour indiquer qu'on a déjà joué l'animation de fin
        private boolean endAnimationFinished; // Flag pour indiquer que l'animation de fin est terminée
        
        public AnimationController(DialogueCharacter character) {
            this.character = character;
            this.animationConfig = null;
            this.startAnimationPlayed = false;
            this.currentLoopAnimationIndex = 0;
            this.lastLoopAnimation = null;
            this.isWaitingForClick = false;
            this.endAnimationPlayed = false;
            this.endAnimationFinished = false;
        }
        
        /**
         * Initialise le contrôleur avec une configuration d'animation
         */
        public void setAnimationConfig(com.widedot.calendar.data.AnimationConfig config) {
            Gdx.app.log("DialogueBox.AnimationController", "setAnimationConfig() appelé - config: " + (config != null ? "non-null (start=" + config.getStartAnimation() + ", loopCount=" + config.getLoopAnimations().size + ")" : "null"));
            this.animationConfig = config;
            this.startAnimationPlayed = false;
            this.currentLoopAnimationIndex = 0;
            this.lastLoopAnimation = null;
            this.isWaitingForClick = false;
            this.endAnimationPlayed = false;
            this.endAnimationFinished = false;
        }
        
        /**
         * Vérifie si on a une configuration d'animation valide
         */
        private boolean hasValidConfig() {
            return animationConfig != null && 
                   (animationConfig.getStartAnimation() != null || 
                    animationConfig.getLoopAnimations().size > 0);
        }
        
        /**
         * Met à jour le contrôleur
         * @param delta Temps écoulé depuis la dernière frame
         */
        public void update(float delta) {
            if (!hasValidConfig()) {
                return;
            }
            
            // Vérifier si l'animation de fin est terminée (sur la première frame si reverse)
            if (endAnimationPlayed && !endAnimationFinished && animationConfig.isEndReverse()) {
                String currentAnimName = character.getCurrentAnimationName();
                if (currentAnimName != null && currentAnimName.equals(animationConfig.getEndAnimation()) && character.isPaused()) {
                    // L'animation reverse est terminée et en pause sur la première frame
                    endAnimationFinished = true;
                }
            }
            
            // Ne pas alterner les animations si on attend un clic
            if (isWaitingForClick) {
                return;
            }
            
            // Ne pas gérer les animations si on a déjà joué l'animation de fin
            if (endAnimationPlayed) {
                return;
            }
            
            // Vérifier si l'animation de start est terminée et qu'on doit passer aux animations de loop
            if (!startAnimationPlayed && animationConfig.getStartAnimation() != null && character.isAnimationFinished()) {
                // Animation de start terminée, passer aux animations de loop
                startAnimationPlayed = true;
                playNextLoopAnimation();
            } else if (startAnimationPlayed && animationConfig.getLoopAnimations().size > 0 && 
                      character.isPlaying() && character.isAnimationFinished()) {
                // Une animation de loop est terminée, passer à la suivante
                playNextLoopAnimation();
            }
        }
        
        /**
         * Déclenche l'animation de start
         */
        public void onStart() {
            Gdx.app.log("DialogueBox.AnimationController", "onStart() appelé");
            
            if (!hasValidConfig()) {
                Gdx.app.error("DialogueBox.AnimationController", "onStart() - Configuration invalide: animationConfig=" + (animationConfig != null ? "non-null" : "null") + ", character=" + (character != null ? "non-null" : "null"));
                return;
            }
            
            Gdx.app.log("DialogueBox.AnimationController", "onStart() - Configuration valide, startAnimation: " + animationConfig.getStartAnimation() + ", loopAnimations: " + animationConfig.getLoopAnimations().size);
            
            // Réinitialiser les flags
            startAnimationPlayed = false;
            currentLoopAnimationIndex = 0;
            lastLoopAnimation = null;
            endAnimationPlayed = false;
            endAnimationFinished = false;
            
            // S'assurer que le personnage n'est pas en pause avant de démarrer l'animation
            boolean wasPaused = character != null && character.isPaused();
            if (wasPaused) {
                Gdx.app.log("DialogueBox.AnimationController", "onStart() - Personnage était en pause, reprise de l'animation");
                character.resumeAnimation();
            }
            
            // Jouer l'animation de start
            if (animationConfig.getStartAnimation() != null) {
                if (character != null) {
                    boolean hasAnimation = character.hasAnimation(animationConfig.getStartAnimation());
                    Gdx.app.log("DialogueBox.AnimationController", "onStart() - Personnage a l'animation '" + animationConfig.getStartAnimation() + "': " + hasAnimation);
                    character.playAnimation(animationConfig.getStartAnimation(), animationConfig.isStartLoop());
                } else {
                    Gdx.app.error("DialogueBox.AnimationController", "onStart() - Character est null !");
                }
            } else if (animationConfig.getLoopAnimations().size > 0) {
                // Pas d'animation de start, commencer directement par la première animation de loop
                Gdx.app.log("DialogueBox.AnimationController", "onStart() - Pas d'animation start, joue première loop");
                startAnimationPlayed = true;
                playNextLoopAnimation();
            } else {
                Gdx.app.error("DialogueBox.AnimationController", "onStart() - Aucune animation configurée (ni start ni loop)");
            }
        }
        
        /**
         * Gère l'animation pendant la frappe d'une phrase
         */
        public void onPhraseTyping() {
            if (!hasValidConfig()) {
                return;
            }
            
            // Ne pas gérer l'animation si on attend un clic
            if (isWaitingForClick) {
                return;
            }
            
            // S'assurer qu'une animation de loop est en cours (après l'animation de start)
            if (startAnimationPlayed && animationConfig.getLoopAnimations().size > 0) {
                if (!character.isPlaying() || character.isAnimationFinished()) {
                    playNextLoopAnimation();
                }
            }
        }
        
        /**
         * Arrête l'animation quand on attend un clic (utilise PlayMode pour geler)
         */
        public void onWaitingForClick() {
            isWaitingForClick = true;
            character.pauseAnimation();
        }
        
        /**
         * Reprend l'animation après un clic
         */
        public void onPhraseResume() {
            if (!hasValidConfig()) {
                return;
            }
            
            isWaitingForClick = false;
            
            if (startAnimationPlayed && animationConfig.getLoopAnimations().size > 0) {
                // Reprendre l'animation de loop en cours (ne pas la relancer)
                String currentAnimName = character.getCurrentAnimationName();
                boolean isLoopAnimation = false;
                for (String loopAnim : animationConfig.getLoopAnimations()) {
                    if (loopAnim.equals(currentAnimName)) {
                        isLoopAnimation = true;
                        break;
                    }
                }
                
                if (isLoopAnimation) {
                    // L'animation de loop est déjà en cours, juste la reprendre
                    character.resumeAnimation();
                } else {
                    // Aucune animation de loop en cours, en lancer une nouvelle
                    playNextLoopAnimation();
                }
            } else if (!startAnimationPlayed && animationConfig.getStartAnimation() != null) {
                // On est encore sur l'animation de start, reprendre l'animation en cours
                character.resumeAnimation();
            }
        }
        
        /**
         * Joue la prochaine animation de loop (alterne si plusieurs animations)
         */
        private void playNextLoopAnimation() {
            if (animationConfig.getLoopAnimations().size == 0) {
                Gdx.app.error("DialogueBox.AnimationController", "playNextLoopAnimation() - Aucune animation de loop disponible");
                return;
            }
            
            // S'assurer que le personnage n'est pas en pause avant de démarrer l'animation
            boolean wasPaused = character != null && character.isPaused();
            if (wasPaused) {
                Gdx.app.log("DialogueBox.AnimationController", "playNextLoopAnimation() - Personnage était en pause, reprise");
                character.resumeAnimation();
            }
            
            // Sélectionner l'animation de loop (alternance si plusieurs)
            String animationName = animationConfig.getLoopAnimations().get(currentLoopAnimationIndex);
            boolean shouldLoop = animationConfig.getLoopAnimationLoops().get(currentLoopAnimationIndex);
            
            character.playAnimation(animationName, shouldLoop);
            lastLoopAnimation = animationName;
            
            // Passer à l'animation suivante pour la prochaine fois (alternance)
            currentLoopAnimationIndex = (currentLoopAnimationIndex + 1) % animationConfig.getLoopAnimations().size;
        }
        
        /**
         * Appelé quand on arrive sur la dernière phrase de la conversation
         * Joue l'animation de fin (reverse si configuré)
         */
        public void onLastPhraseReached() {
            if (!hasValidConfig()) {
                return;
            }
            
            // Ne jouer qu'une seule fois
            if (endAnimationPlayed) {
                return;
            }
            
            endAnimationPlayed = true;
            
            // Jouer l'animation de fin si configurée
            if (animationConfig.getEndAnimation() != null && character.hasAnimation(animationConfig.getEndAnimation())) {
                // Arrêter l'animation de loop en cours si elle est active
                String currentAnimName = character.getCurrentAnimationName();
                boolean isLoopAnimation = false;
                for (String loopAnim : animationConfig.getLoopAnimations()) {
                    if (loopAnim.equals(currentAnimName)) {
                        isLoopAnimation = true;
                        break;
                    }
                }
                
                if (isLoopAnimation) {
                    // Mettre en pause l'animation de loop en cours
                    character.pauseAnimation();
                }
                
                // Jouer l'animation de fin (reverse si configuré)
                if (animationConfig.isEndReverse()) {
                    int startFrame = animationConfig.getEndStartFrame();
                    character.playAnimationReversed(animationConfig.getEndAnimation(), startFrame);
                } else {
                    character.playAnimation(animationConfig.getEndAnimation(), false);
                }
            }
        }
        
        /**
         * Vérifie si l'animation de fin est terminée (sur la première frame si reverse)
         */
        public boolean isEndAnimationFinished() {
            return endAnimationFinished;
        }
        
        /**
         * Redémarre la conversation (appelé quand on clique sur le personnage après la fin)
         */
        public void restartConversation() {
            if (!hasValidConfig()) {
                return;
            }
            
            // Réinitialiser les flags
            endAnimationFinished = false;
            endAnimationPlayed = false;
            // Redémarrer avec l'animation de start
            onStart();
        }
        
        /**
         * Gère la fin de conversation : réinitialise l'animation
         */
        public void onConversationEnd() {
            // Réinitialiser l'animation
            resetToIdle();
        }
        
        /**
         * Réinitialise l'animation à l'état idle
         */
        public void resetToIdle() {
            // Réinitialiser tous les flags
            startAnimationPlayed = false;
            currentLoopAnimationIndex = 0;
            lastLoopAnimation = null;
            isWaitingForClick = false;
            endAnimationPlayed = false;
            endAnimationFinished = false;
            
            // Jouer l'animation de start (ou la première animation de loop) et s'arrêter sur la première frame
            if (hasValidConfig()) {
                String idleAnimation = null;
                if (animationConfig.getStartAnimation() != null) {
                    idleAnimation = animationConfig.getStartAnimation();
                } else if (animationConfig.getLoopAnimations().size > 0) {
                    idleAnimation = animationConfig.getLoopAnimations().get(0);
                }
                
                if (idleAnimation != null && character.hasAnimation(idleAnimation)) {
                    character.playAnimation(idleAnimation, false);
                    // Mettre en pause immédiatement pour rester sur la première frame
                    character.pauseAnimation();
                }
            }
        }
    }
}

