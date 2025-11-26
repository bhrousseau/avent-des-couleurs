package com.widedot.calendar.credits;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Représente les données d'un générique de fin chargées depuis JSON
 */
public class CreditsData {
    private final String musicPath;
    private final Color backgroundColor;
    private final Array<CreditsElement> elements;
    
    private CreditsData(String musicPath, Color backgroundColor, Array<CreditsElement> elements) {
        this.musicPath = musicPath;
        this.backgroundColor = backgroundColor;
        this.elements = elements;
    }
    
    /**
     * Charge les données de crédits depuis un fichier JSON
     * @param jsonPath Chemin vers le fichier JSON
     * @return Les données de crédits ou null en cas d'erreur
     */
    public static CreditsData load(String jsonPath) {
        try {
            FileHandle file = Gdx.files.internal(jsonPath);
            if (!file.exists()) {
                Gdx.app.error("CreditsData", "Fichier de crédits introuvable: " + jsonPath);
                return null;
            }
            
            JsonReader jsonReader = new JsonReader();
            JsonValue root = jsonReader.parse(file);
            
            // Charger la musique
            String musicPath = root.getString("music", null);
            
            // Charger la couleur de fond
            Color backgroundColor = Color.BLACK;
            JsonValue bgJson = root.get("background");
            if (bgJson != null) {
                if (bgJson.isArray()) {
                    // Format [r, g, b, a]
                    backgroundColor = new Color(
                        bgJson.get(0).asFloat(),
                        bgJson.get(1).asFloat(),
                        bgJson.get(2).asFloat(),
                        bgJson.size() > 3 ? bgJson.get(3).asFloat() : 1.0f
                    );
                }
            }
            
            // Charger les éléments
            Array<CreditsElement> elements = new Array<>();
            JsonValue elementsJson = root.get("elements");
            if (elementsJson != null && elementsJson.isArray()) {
                // Collecter tous les éléments JSON
                Array<JsonValue> elementJsonList = new Array<>();
                for (JsonValue elementJson = elementsJson.child; elementJson != null; elementJson = elementJson.next) {
                    elementJsonList.add(elementJson);
                }
                
                // Calculer les temps de début des groupes et stocker les temps de fin pour les éléments normaux
                ObjectMap<String, Float> groupStartTimes = new ObjectMap<>(); // groupId -> startTime du groupe
                ObjectMap<String, Float> groupDurations = new ObjectMap<>(); // groupId -> duration du groupe
                ObjectMap<JsonValue, Float> elementEndTimes = new ObjectMap<>(); // elementJson -> endTime (pour éléments normaux)
                float currentTime = 0.0f;
                
                for (JsonValue elementJson : elementJsonList) {
                    String groupId = elementJson.getString("groupId", null);
                    if (groupId != null && !groupId.isEmpty()) {
                        // Élément de groupe
                        if (!groupStartTimes.containsKey(groupId)) {
                            // Premier élément du groupe : l'offset définit quand le groupe commence
                            float offset = elementJson.getFloat("offset", 0.0f);
                            float groupStartTime = currentTime + offset;
                            groupStartTimes.put(groupId, groupStartTime);
                            // Enregistrer la durée du groupe
                            float groupDuration = elementJson.getFloat("groupDuration");
                            groupDurations.put(groupId, groupDuration);
                        }
                        
                        // Vérifier si c'est le dernier élément du groupe
                        boolean isLastInGroup = true;
                        int currentIndex = elementJsonList.indexOf(elementJson, true);
                        for (int i = currentIndex + 1; i < elementJsonList.size; i++) {
                            String nextGroupId = elementJsonList.get(i).getString("groupId", null);
                            if (groupId.equals(nextGroupId)) {
                                isLastInGroup = false;
                                break;
                            }
                        }
                        
                        // Si c'est le dernier élément du groupe, mettre à jour currentTime
                        if (isLastInGroup) {
                            float groupStartTime = groupStartTimes.get(groupId);
                            float groupDuration = groupDurations.get(groupId);
                            currentTime = groupStartTime + groupDuration;
                        }
                    } else {
                        // Élément normal : calculer le temps de fin et mettre à jour currentTime
                        float offset = elementJson.getFloat("offset", 0.0f);
                        float duration = elementJson.getFloat("duration", 1.0f);
                        float endTime = currentTime + offset + duration;
                        elementEndTimes.put(elementJson, endTime);
                        currentTime = endTime;
                    }
                }
                
                // Parser les éléments avec les bonnes références temporelles
                float previousEndTime = 0.0f;
                String lastProcessedGroupId = null;
                for (JsonValue elementJson : elementJsonList) {
                    String groupId = elementJson.getString("groupId", null);
                    
                    if (groupId != null && !groupId.isEmpty()) {
                        // Élément de groupe : utiliser le temps de début du groupe
                        float groupStartTime = groupStartTimes.get(groupId, 0.0f);
                        Float groupDuration = groupDurations.get(groupId);
                        CreditsElement element = CreditsElement.parse(elementJson, 0.0f, groupStartTime, groupDuration);
                        if (element != null) {
                            elements.add(element);
                        }
                        
                        // Si c'est le dernier élément du groupe, mettre à jour previousEndTime
                        boolean isLastInGroup = true;
                        int currentIndex = elementJsonList.indexOf(elementJson, true);
                        for (int i = currentIndex + 1; i < elementJsonList.size; i++) {
                            String nextGroupId = elementJsonList.get(i).getString("groupId", null);
                            if (groupId.equals(nextGroupId)) {
                                isLastInGroup = false;
                                break;
                            }
                        }
                        if (isLastInGroup && !groupId.equals(lastProcessedGroupId)) {
                            previousEndTime = groupStartTime + groupDuration;
                            lastProcessedGroupId = groupId;
                        }
                    } else {
                        // Élément normal : utiliser le temps de fin stocké
                        Float endTime = elementEndTimes.get(elementJson);
                        if (endTime != null) {
                            CreditsElement element = CreditsElement.parse(elementJson, previousEndTime, 0.0f, null);
                            if (element != null) {
                                elements.add(element);
                            }
                            previousEndTime = endTime;
                        }
                    }
                }
            }
            
            Gdx.app.log("CreditsData", "Crédits chargés: " + elements.size + " éléments");
            return new CreditsData(musicPath, backgroundColor, elements);
            
        } catch (Exception e) {
            Gdx.app.error("CreditsData", "Erreur lors du chargement des crédits: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
    
    public String getMusicPath() {
        return musicPath;
    }
    
    public Color getBackgroundColor() {
        return backgroundColor;
    }
    
    public Array<CreditsElement> getElements() {
        return elements;
    }
    
    /**
     * Calcule la durée totale du générique
     */
    public float getTotalDuration() {
        if (elements.size == 0) {
            return 0.0f;
        }
        
        // Pour les groupes, la durée totale doit être calculée en tenant compte
        // de la fin de chaque groupe (groupStartTime + groupDuration)
        // et non pas startTime + duration de chaque élément individuel
        float maxEndTime = 0.0f;
        ObjectMap<String, Float> groupEndTimes = new ObjectMap<>();
        
        for (CreditsElement element : elements) {
            String groupId = element.getGroupId();
            if (groupId != null && !groupId.isEmpty()) {
                // Élément de groupe : calculer la fin du groupe
                Float groupDuration = element.getGroupDuration();
                if (groupDuration != null) {
                    // Trouver le startTime du groupe (offset 0 du premier élément)
                    float groupStartTime = element.getStartTime() - element.getOffset();
                    float groupEndTime = groupStartTime + groupDuration;
                    
                    // Garder le maximum pour ce groupe
                    Float existingEndTime = groupEndTimes.get(groupId);
                    if (existingEndTime == null || groupEndTime > existingEndTime) {
                        groupEndTimes.put(groupId, groupEndTime);
                    }
                }
            } else {
                // Élément normal : startTime + duration
                float endTime = element.getStartTime() + element.getDuration();
                if (endTime > maxEndTime) {
                    maxEndTime = endTime;
                }
            }
        }
        
        // Prendre le maximum entre les groupes et les éléments normaux
        for (Float groupEndTime : groupEndTimes.values()) {
            if (groupEndTime > maxEndTime) {
                maxEndTime = groupEndTime;
            }
        }
        
        return maxEndTime;
    }
}

