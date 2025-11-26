package com.widedot.calendar.data;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

/**
 * Classe représentant les données d'une séquence de dialogue (intro/victory/anecdotes)
 * Format JSON attendu :
 * {
 *   "intro": {
 *     "autoAdvance": true,
 *     "loop": false,
 *     "animations": {
 *       "start": "floating",
 *       "loop": ["floating"],
 *       "end": "floating"
 *     },
 *     "dialogues": [
 *       {
 *         "character": "tomato",
 *         "position": "left",
 *         "phrases": ["phrase1", "phrase2"]
 *       }
 *     ]
 *   }
 * }
 */
public class DialogueData {
    private final String sequenceName;
    private final boolean autoAdvance;
    private final boolean loop;
    private final String nextSequence; // Séquence à charger automatiquement après celle-ci
    private final String defaultCharacter;
    private final String defaultPosition;
    private final float defaultScale;
    private final AnimationConfig defaultAnimations;
    private final Array<DialogueEntry> dialogues;
    
    private DialogueData(String sequenceName, boolean autoAdvance, boolean loop, String nextSequence, String defaultCharacter, String defaultPosition, float defaultScale, AnimationConfig defaultAnimations, Array<DialogueEntry> dialogues) {
        this.sequenceName = sequenceName;
        this.autoAdvance = autoAdvance;
        this.loop = loop;
        this.nextSequence = nextSequence;
        this.defaultCharacter = defaultCharacter;
        this.defaultPosition = defaultPosition;
        this.defaultScale = defaultScale;
        this.defaultAnimations = defaultAnimations;
        this.dialogues = dialogues;
    }
    
    /**
     * Charge une séquence de dialogue depuis un fichier JSON
     * @param conversationPath Le chemin vers le fichier de conversation
     * @param sequenceName Le nom de la séquence à charger (ex: "intro", "victory", "anecdotes")
     * @return Les données de dialogue ou null en cas d'erreur
     */
    public static DialogueData load(String conversationPath, String sequenceName) {
        if (conversationPath == null || conversationPath.isEmpty()) {
            Gdx.app.log("DialogueData", "Aucun chemin de conversation fourni");
            return null;
        }
        
        if (sequenceName == null || sequenceName.isEmpty()) {
            Gdx.app.log("DialogueData", "Aucun nom de séquence fourni");
            return null;
        }
        
        try {
            FileHandle file = Gdx.files.internal(conversationPath);
            if (!file.exists()) {
                Gdx.app.error("DialogueData", "Fichier de conversation non trouvé: " + conversationPath);
                return null;
            }
            
            JsonReader jsonReader = new JsonReader();
            JsonValue root = jsonReader.parse(file);
            
            // Charger la séquence demandée
            JsonValue sequence = root.get(sequenceName);
            if (sequence == null) {
                Gdx.app.error("DialogueData", "Séquence '" + sequenceName + "' non trouvée dans " + conversationPath);
                return null;
            }
            
            // Parser autoAdvance (défaut: false)
            boolean autoAdvance = sequence.getBoolean("autoAdvance", false);
            
            // Parser loop (défaut: false)
            boolean loop = sequence.getBoolean("loop", false);
            
            // Parser nextSequence (optionnel, pour l'enchaînement automatique)
            String nextSequence = sequence.getString("nextSequence", null);
            
            // Parser character, position et scaleY par défaut de la séquence
            // scaleY est la hauteur relative au viewport (1.0 = hauteur du viewport)
            String defaultCharacter = sequence.getString("character", null);
            String defaultPosition = sequence.getString("position", "left");
            float defaultScale = sequence.getFloat("scaleY", 0.5f);
            
            // Parser les animations par défaut de la séquence
            AnimationConfig defaultAnimations = AnimationConfig.parse(sequence.get("animations"));
            
            // Parser les dialogues
            JsonValue dialoguesJson = sequence.get("dialogues");
            if (dialoguesJson == null || !dialoguesJson.isArray()) {
                Gdx.app.error("DialogueData", "Séquence '" + sequenceName + "' invalide: 'dialogues' manquant ou invalide");
                return null;
            }
            
            Array<DialogueEntry> dialogues = new Array<>();
            
            for (JsonValue dialogueJson = dialoguesJson.child; dialogueJson != null; dialogueJson = dialogueJson.next) {
                // Hériter de la séquence si non défini dans le dialogue
                String character = dialogueJson.getString("character", defaultCharacter);
                String position = dialogueJson.getString("position", defaultPosition);
                float scale = dialogueJson.getFloat("scaleY", defaultScale);
                
                if (character == null) {
                    Gdx.app.error("DialogueData", "Dialogue invalide: character manquant (ni dans dialogue ni dans séquence)");
                    continue;
                }
                
                // Charger les phrases (peuvent être des strings ou des objets avec question)
                Array<PhraseEntry> phrases = new Array<>();
                JsonValue phrasesJson = dialogueJson.get("phrases");
                if (phrasesJson != null && phrasesJson.isArray()) {
                    for (JsonValue phrase = phrasesJson.child; phrase != null; phrase = phrase.next) {
                        if (phrase.isString()) {
                            // Format simple : string
                            phrases.add(new PhraseEntry(phrase.asString()));
                        } else if (phrase.isObject()) {
                            // Format avec question : objet avec "text" et optionnellement "question"
                            String text = phrase.getString("text", null);
                            if (text == null || text.isEmpty()) {
                                Gdx.app.error("DialogueData", "Phrase invalide: 'text' manquant dans l'objet phrase");
                                continue;
                            }
                            String questionName = phrase.getString("question", null);
                            phrases.add(new PhraseEntry(text, questionName));
                        } else {
                            Gdx.app.error("DialogueData", "Phrase invalide: format non reconnu (doit être string ou objet)");
                        }
                    }
                }
                
                if (phrases.size == 0) {
                    Gdx.app.error("DialogueData", "Dialogue invalide: aucune phrase trouvée");
                    continue;
                }
                
                // Parser les animations du dialogue (optionnel, fusionne avec defaultAnimations)
                AnimationConfig dialogueAnimations = AnimationConfig.parse(dialogueJson.get("animations"));
                AnimationConfig finalAnimations = AnimationConfig.merge(defaultAnimations, dialogueAnimations);
                
                dialogues.add(new DialogueEntry(character, position, phrases, finalAnimations, scale));
            }
            
            if (dialogues.size == 0) {
                Gdx.app.error("DialogueData", "Aucun dialogue valide trouvé dans la séquence '" + sequenceName + "'");
                return null;
            }
            
            Gdx.app.log("DialogueData", "Séquence '" + sequenceName + "' chargée: " + dialogues.size + " dialogues, autoAdvance: " + autoAdvance + ", loop: " + loop + ", nextSequence: " + (nextSequence != null ? nextSequence : "none"));
            return new DialogueData(sequenceName, autoAdvance, loop, nextSequence, defaultCharacter, defaultPosition, defaultScale, defaultAnimations, dialogues);
            
        } catch (Exception e) {
            Gdx.app.error("DialogueData", "Erreur lors du chargement de la séquence: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
    
    public String getSequenceName() {
        return sequenceName;
    }
    
    public boolean isAutoAdvance() {
        return autoAdvance;
    }
    
    public boolean isLoop() {
        return loop;
    }
    
    public String getNextSequence() {
        return nextSequence;
    }
    
    public String getDefaultCharacter() {
        return defaultCharacter;
    }
    
    public String getDefaultPosition() {
        return defaultPosition;
    }
    
    public AnimationConfig getDefaultAnimations() {
        return defaultAnimations;
    }
    
    public Array<DialogueEntry> getDialogues() {
        return dialogues;
    }
    
    public boolean hasData() {
        return dialogues != null && dialogues.size > 0;
    }
}

