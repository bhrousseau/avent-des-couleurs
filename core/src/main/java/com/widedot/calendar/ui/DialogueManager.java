package com.widedot.calendar.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.widedot.calendar.data.AnimationConfig;
import com.widedot.calendar.data.DialogueData;
import com.widedot.calendar.data.DialogueEntry;

/**
 * Gère une séquence de dialogues (intro/victory/anecdotes) avec plusieurs personnages
 * Simplifie l'utilisation dans les screens en pilotant DialogueBox et DialogueCharacter
 */
public class DialogueManager {
    private static final float CHARACTER_PADDING = 20f;
    
    private DialogueData dialogueData;
    private Viewport viewport;
    
    // Chemin de conversation et séquence actuelle (pour permettre le rechargement)
    private String conversationPath;
    private String currentSequenceName;
    
    // Flag pour indiquer si la séquence est terminée et qu'on attend un clic pour charger une nouvelle séquence
    private boolean sequenceFinished;
    private boolean waitingForNextSequenceClick;
    
    // DialogueBox et DialogueCharacter actuels
    private DialogueBox currentDialogueBox;
    private DialogueCharacter currentCharacter;
    
    // Index du dialogue actuel dans la séquence
    private int currentDialogueIndex;
    
    // Map des personnages chargés (pour éviter de les recréer)
    private ObjectMap<String, DialogueCharacter> characterCache;
    
    // État pour gérer autoAdvance
    private boolean waitingForCharacterClick;
    
    // Handler pour les clics sur les boutons (stocké pour le réappliquer aux nouveaux DialogueBox)
    private DialogueBox.ButtonClickHandler buttonClickHandler;
    
    // Callback pour les questions détectées (stocké pour le réappliquer aux nouveaux DialogueBox)
    private DialogueBox.QuestionCallback questionCallback;
    
    // Callback pour la fin de la séquence
    public interface SequenceEndCallback {
        void onSequenceEnd();
    }
    
    private SequenceEndCallback endCallback;
    
    /**
     * Constructeur
     * @param conversationPath Chemin vers le fichier JSON de conversation
     * @param sequenceName Nom de la séquence à charger (ex: "intro", "ending")
     * @param viewport Le viewport pour le rendu
     */
    public DialogueManager(String conversationPath, String sequenceName, Viewport viewport) {
        this.viewport = viewport;
        this.conversationPath = conversationPath;
        this.characterCache = new ObjectMap<>();
        this.currentDialogueIndex = 0;
        this.sequenceFinished = false;
        this.waitingForNextSequenceClick = false;
        
        // Charger les données de dialogue
        loadSequence(sequenceName);
    }
    
    /**
     * Charge une nouvelle séquence de dialogue
     * @param sequenceName Nom de la séquence à charger (ex: "victory", "anecdotes")
     */
    public void loadSequence(String sequenceName) {
        if (conversationPath == null || conversationPath.isEmpty()) {
            Gdx.app.error("DialogueManager", "Impossible de charger la séquence: conversationPath non défini");
            return;
        }
        
        this.currentSequenceName = sequenceName;
        this.sequenceFinished = false;
        this.waitingForNextSequenceClick = false;
        this.currentDialogueIndex = 0;
        
        // Charger les données de dialogue
        this.dialogueData = DialogueData.load(conversationPath, sequenceName);
        
        if (dialogueData == null || !dialogueData.hasData()) {
            Gdx.app.error("DialogueManager", "Impossible de charger la séquence '" + sequenceName + "' depuis " + conversationPath);
            return;
        }
        
        // Initialiser le premier dialogue
        startDialogue(0);
    }
    
    /**
     * Démarre un dialogue à l'index spécifié
     */
    private void startDialogue(int index) {
        if (dialogueData == null) {
            return;
        }
        
        // Si on dépasse la fin de la séquence
        if (index >= dialogueData.getDialogues().size) {
            // Si loop est activé, recommencer au début
            if (dialogueData.isLoop()) {
                Gdx.app.log("DialogueManager", "Fin de séquence atteinte, boucle activée - retour au début");
                startDialogue(0);
                return;
            }
            
            // Si autoAdvance est activé ET que nextSequence est défini, charger automatiquement la séquence suivante
            if (dialogueData.isAutoAdvance()) {
                String nextSequence = dialogueData.getNextSequence();
                if (nextSequence != null && !nextSequence.isEmpty()) {
                    Gdx.app.log("DialogueManager", "Fin de séquence atteinte avec autoAdvance, chargement automatique de: " + nextSequence);
                    loadSequence(nextSequence);
                    return;
                }
            }
            
            // Sinon, fin de la séquence
            sequenceFinished = true;
            if (endCallback != null) {
                endCallback.onSequenceEnd();
            }
            return;
        }
        
        DialogueEntry dialogue = dialogueData.getDialogues().get(index);
        AnimationConfig animations = dialogue.getAnimations();
        
        if (animations == null) {
            Gdx.app.error("DialogueManager", "Dialogue " + index + " invalide: aucune animation configurée");
            startDialogue(index + 1);
            return;
        }

        // Obtenir ou créer le personnage avec le scale du dialogue
        float scale = dialogue.getScale();
        DialogueCharacter character = getOrCreateCharacter(dialogue.getCharacter(), scale);
        if (character == null) {
            Gdx.app.error("DialogueManager", "Impossible de créer le personnage: " + dialogue.getCharacter());
            startDialogue(index + 1);
            return;
        }
        
        // Configurer le flip selon la position
        boolean flipX = dialogue.isRight();
        character.setFlipX(flipX);
        
        // Sauvegarder le personnage actuel
        currentCharacter = character;
        
        // Réinitialiser l'état d'attente
        waitingForCharacterClick = false;
        
        // Toujours créer un nouveau DialogueBox pour chaque dialogue
        if (currentDialogueBox != null) {
            currentDialogueBox.dispose();
        }
        currentDialogueBox = new DialogueBox(character);
        
        // Initialiser DialogueBox avec les phrases, la position et les animations
        // L'AnimationController gérera le démarrage de l'animation via onStart()
        initializeDialogueBoxWithPhrases(dialogue.getPhrases(), dialogue.isRight(), animations);
        
        // Réappliquer le button click handler si défini (pour les nouveaux DialogueBox)
        if (buttonClickHandler != null && currentDialogueBox != null) {
            currentDialogueBox.setButtonClickHandler(buttonClickHandler);
        }
        
        // Réappliquer le question callback si défini
        if (questionCallback != null && currentDialogueBox != null) {
            currentDialogueBox.setQuestionCallback(questionCallback);
        }
        
        currentDialogueIndex = index;
    }
    
    /**
     * Obtient ou crée un personnage depuis le cache
     * @param characterName Le nom du personnage
     * @param scaleY L'échelle Y relative au viewport (1.0 = hauteur du viewport)
     */
    private DialogueCharacter getOrCreateCharacter(String characterName, float scaleY) {
        // Créer une clé unique pour le cache incluant le scaleY
        // Si le scaleY est différent, on doit créer un nouveau personnage
        String cacheKey = characterName + "_scaleY_" + scaleY;
        
        // Vérifier le cache
        if (characterCache.containsKey(cacheKey)) {
            DialogueCharacter cachedCharacter = characterCache.get(cacheKey);
            // Recalculer la taille avec le viewport actuel et mettre à jour le personnage
            float currentCharacterSize = viewport.getWorldHeight() * scaleY;
            cachedCharacter.setCharacterSize(currentCharacterSize);
            return cachedCharacter;
        }
        
        // Créer le personnage
        String atlasPath = getCharacterAtlasPath(characterName);
        if (atlasPath == null) {
            return null;
        }
        
        // Calculer la taille en fonction du scaleY relatif au viewport (comme les crédits)
        // scaleY = 1.0 signifie hauteur du viewport
        float characterSize = viewport.getWorldHeight() * scaleY;
        
        DialogueCharacter character = new DialogueCharacter(atlasPath, characterSize);
        characterCache.put(cacheKey, character);
        
        return character;
    }
    
    /**
     * Obtient le chemin de l'atlas pour un personnage
     */
    private String getCharacterAtlasPath(String characterName) {
        // Mapping des noms de personnages vers leurs chemins d'atlas
        if ("master".equals(characterName)) {
            return "images/characters/master/master.atlas";
        } else if ("tomato".equals(characterName)) {
            return "images/characters/tomato/tomato.atlas";
        }
        
        // Par défaut, essayer le format standard
        return "images/characters/" + characterName + "/" + characterName + ".atlas";
    }
    
    /**
     * Obtient le personnage actuel depuis DialogueBox (méthode utilitaire)
     * Note: Cette méthode nécessite un accès au personnage de DialogueBox
     * Pour l'instant, on utilise currentCharacter qui est mis à jour dans startDialogue
     */
    private DialogueCharacter getCharacterFromDialogueBox() {
        // On utilise currentCharacter qui est mis à jour dans startDialogue
        return currentCharacter;
    }
    
    /**
     * Initialise DialogueBox avec des phrases directement et les animations
     */
    private void initializeDialogueBoxWithPhrases(Array<com.widedot.calendar.data.PhraseEntry> phrases, boolean positionRight, AnimationConfig animations) {
        if (currentDialogueBox != null && phrases != null && phrases.size > 0) {
            // Passer l'information loop depuis dialogueData
            boolean loop = dialogueData != null && dialogueData.isLoop();
            currentDialogueBox.initializeWithPhrases(phrases, viewport, positionRight, animations, loop);
            // Réappliquer le question callback après l'initialisation
            if (questionCallback != null) {
                currentDialogueBox.setQuestionCallback(questionCallback);
            }
        } else {
            Gdx.app.error("DialogueManager", "Impossible d'initialiser DialogueBox - currentDialogueBox: " + (currentDialogueBox != null) + ", phrases: " + (phrases != null ? phrases.size : "null"));
        }
    }
    
    /**
     * Met à jour la séquence
     */
    public void update(float delta) {
        // Mettre à jour la taille du personnage actuel avec le viewport actuel
        if (currentCharacter != null && dialogueData != null && currentDialogueIndex >= 0 && currentDialogueIndex < dialogueData.getDialogues().size) {
            DialogueEntry currentDialogue = dialogueData.getDialogues().get(currentDialogueIndex);
            float scaleY = currentDialogue.getScale();
            float currentCharacterSize = viewport.getWorldHeight() * scaleY;
            currentCharacter.setCharacterSize(currentCharacterSize);
        }
        
        if (currentDialogueBox != null) {
            currentDialogueBox.update(delta);
        }
        
        if (currentCharacter != null) {
            currentCharacter.update(delta);
        }
        
        // Si on est sur le dernier dialogue et qu'il est terminé, vérifier si on doit préparer une transition
        // (victory -> anecdotes). On force la visibilité AVANT que la séquence se termine
        if (currentDialogueBox != null && currentDialogueBox.isDialogueFinished() && 
            dialogueData != null && currentDialogueIndex == dialogueData.getDialogues().size - 1 &&
            endCallback != null && !sequenceFinished) {
            // On est sur le dernier dialogue terminé, et on a un callback configuré
            // Cela signifie qu'on attend probablement une transition (victory -> anecdotes)
            // Forcer la visibilité du personnage AVANT que la séquence se termine
            currentDialogueBox.setKeepCharacterVisible(true);
        }
        
        // Si autoAdvance est activé et que le dialogue est terminé, passer au suivant automatiquement
        if (dialogueData != null && dialogueData.isAutoAdvance() && 
            currentDialogueBox != null && currentDialogueBox.isDialogueFinished() &&
            !waitingForCharacterClick) {
            startDialogue(currentDialogueIndex + 1);
        }
    }
    
    /**
     * Gère les clics
     */
    public boolean handleClick(float x, float y) {
        if (currentDialogueBox == null) {
            return false;
        }
        
        // Si la séquence est terminée et qu'on attend un clic pour charger une nouvelle séquence
        if (sequenceFinished && waitingForNextSequenceClick) {
            // Vérifier si le clic est sur le personnage
            Rectangle characterBounds = currentDialogueBox.getCharacterBounds();
            if (characterBounds != null && characterBounds.contains(x, y)) {
                // Le clic sur le personnage sera géré par le callback externe
                // (QuestionAnswerGameScreen chargera "anecdotes")
                return false; // Laisser le screen gérer le chargement
            }
            return false;
        }
        
        // Si on attend un clic sur le personnage (autoAdvance = false)
        if (waitingForCharacterClick && currentDialogueBox != null) {
            // Vérifier si le clic est sur le personnage
            Rectangle characterBounds = currentDialogueBox.getCharacterBounds();
            if (characterBounds != null && characterBounds.contains(x, y)) {
                waitingForCharacterClick = false;
                startDialogue(currentDialogueIndex + 1);
                return true;
            }
            // Le clic n'est pas sur le personnage, ne pas gérer
            return false;
        }
        
        // Gérer les clics sur DialogueBox
        boolean allPhrasesDisplayed = currentDialogueBox.areAllPhrasesDisplayed();
        boolean handled = currentDialogueBox.handleClick(x, y);
        
        // Si le dialogue est terminé et qu'on a cliqué
        if (handled && allPhrasesDisplayed && currentDialogueBox.isDialogueFinished()) {
            // Si autoAdvance est désactivé, attendre un clic sur le personnage
            if (dialogueData != null && !dialogueData.isAutoAdvance()) {
                waitingForCharacterClick = true;
            } else {
                // Sinon, passer au dialogue suivant automatiquement
                startDialogue(currentDialogueIndex + 1);
            }
        }
        
        return handled;
    }
    
    /**
     * Vérifie si le dialogue actuel est terminé
     */
    private boolean isCurrentDialogueFinished() {
        if (currentDialogueBox == null) {
            return false;
        }
        
        // Vérifier si le dialogue est marqué comme terminé
        if (currentDialogueBox.isDialogueFinished()) {
            return true;
        }
        
        // Sinon, vérifier si toutes les phrases ont été affichées et qu'on attend un clic
        return currentDialogueBox.areAllPhrasesDisplayed() && 
               currentDialogueBox.isVisible() && 
               currentDialogueBox.isWaitingForClick();
    }
    
    /**
     * Vérifie si on peut passer au dialogue suivant
     */
    private boolean canAdvanceToNextDialogue() {
        if (currentDialogueBox == null) {
            return false;
        }
        
        // Si le dialogue est marqué comme terminé, on peut passer au suivant
        if (currentDialogueBox.isDialogueFinished()) {
            return true;
        }
        
        // Sinon, vérifier si toutes les phrases sont affichées et qu'on a cliqué
        return currentDialogueBox.areAllPhrasesDisplayed();
    }
    
    /**
     * Dessine la séquence
     */
    public void draw(SpriteBatch batch) {
        if (currentDialogueBox != null) {
            currentDialogueBox.draw(batch, viewport);
        }
    }
    
    /**
     * Définit le callback de fin de séquence
     */
    public void setEndCallback(SequenceEndCallback callback) {
        this.endCallback = callback;
    }
    
    /**
     * Vérifie si la séquence est visible
     * Retourne true si la boîte est visible OU si le personnage doit rester visible (hasConversation)
     */
    public boolean isVisible() {
        if (currentDialogueBox == null) {
            return false;
        }
        // Le personnage reste visible même si la boîte est fermée (hasConversation)
        // Donc on retourne true si soit la boîte est visible, soit il y a une conversation active
        return currentDialogueBox.isVisible() || currentDialogueBox.hasConversation();
    }
    
    /**
     * Définit le handler pour les clics sur les boutons (délègue à DialogueBox)
     */
    public void setButtonClickHandler(DialogueBox.ButtonClickHandler handler) {
        this.buttonClickHandler = handler;
        if (currentDialogueBox != null) {
            currentDialogueBox.setButtonClickHandler(handler);
        }
    }
    
    /**
     * Définit le callback pour les questions détectées (délègue à DialogueBox)
     */
    public void setQuestionCallback(DialogueBox.QuestionCallback callback) {
        this.questionCallback = callback;
        if (currentDialogueBox != null) {
            currentDialogueBox.setQuestionCallback(callback);
        }
    }
    
    /**
     * Force l'affichage immédiat (pour les jeux déjà résolus)
     */
    public void showImmediately() {
        if (currentDialogueBox != null) {
            currentDialogueBox.showImmediately();
        }
    }
    
    /**
     * Vérifie si la séquence est terminée
     */
    public boolean isSequenceFinished() {
        return sequenceFinished;
    }
    
    /**
     * Active l'attente d'un clic sur le personnage pour charger une nouvelle séquence
     * (appelé après la fin de "victory" pour permettre le chargement de "anecdotes")
     */
    public void setWaitingForNextSequenceClick(boolean waiting) {
        this.waitingForNextSequenceClick = waiting;
        // Forcer la visibilité du personnage si on attend un clic pour une nouvelle séquence
        if (currentDialogueBox != null) {
            currentDialogueBox.setKeepCharacterVisible(waiting);
        }
    }
    
    /**
     * Obtient le DialogueBox actuel
     */
    public DialogueBox getCurrentDialogueBox() {
        return currentDialogueBox;
    }
    
    /**
     * Obtient le nom de la séquence actuelle
     */
    public String getCurrentSequenceName() {
        return currentSequenceName;
    }
    
    /**
     * Vérifie si un clic sur le personnage est attendu pour charger une nouvelle séquence
     */
    public boolean isWaitingForNextSequenceClick() {
        return waitingForNextSequenceClick;
    }
    
    /**
     * Obtient les bounds du personnage (pour la détection de clic)
     */
    public Rectangle getCharacterBounds() {
        if (currentDialogueBox != null) {
            return currentDialogueBox.getCharacterBounds();
        }
        return null;
    }
    
    /**
     * Libère les ressources
     */
    public void dispose() {
        if (currentDialogueBox != null) {
            currentDialogueBox.dispose();
            currentDialogueBox = null;
        }
        
        // Les personnages sont gérés par ResourceManager, on ne les dispose pas
        characterCache.clear();
    }
}

