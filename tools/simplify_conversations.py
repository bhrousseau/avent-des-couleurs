#!/usr/bin/env python3
"""
Script pour simplifier les fichiers de conversation en déplaçant character et position au niveau de la séquence
"""

import json
import os
import sys
from pathlib import Path

def simplify_file(file_path):
    """Simplifie un fichier de conversation"""
    print(f"Simplification de {file_path}...")
    
    with open(file_path, 'r', encoding='utf-8') as f:
        data = json.load(f)
    
    modified = False
    
    # Traiter chaque séquence (victory, anecdotes, intro, etc.)
    for sequence_name, sequence_data in data.items():
        if not isinstance(sequence_data, dict) or "dialogues" not in sequence_data:
            continue
        
        dialogues = sequence_data.get("dialogues", [])
        if not isinstance(dialogues, list) or len(dialogues) == 0:
            continue
        
        # Trouver le character et position les plus communs dans les dialogues
        character_counts = {}
        position_counts = {}
        
        for dialogue in dialogues:
            if isinstance(dialogue, dict):
                char = dialogue.get("character")
                pos = dialogue.get("position")
                if char:
                    character_counts[char] = character_counts.get(char, 0) + 1
                if pos:
                    position_counts[pos] = position_counts.get(pos, 0) + 1
        
        # Déterminer les valeurs par défaut (les plus fréquentes)
        default_character = max(character_counts.items(), key=lambda x: x[1])[0] if character_counts else None
        default_position = max(position_counts.items(), key=lambda x: x[1])[0] if position_counts else "left"
        
        # Si tous les dialogues ont le même character et position, les déplacer au niveau de la séquence
        all_same_character = all(d.get("character") == default_character for d in dialogues if isinstance(d, dict))
        all_same_position = all(d.get("position") == default_position for d in dialogues if isinstance(d, dict))
        
        if all_same_character and all_same_position and default_character:
            # Déplacer character et position au niveau de la séquence
            if "character" not in sequence_data:
                sequence_data["character"] = default_character
                modified = True
            if "position" not in sequence_data:
                sequence_data["position"] = default_position
                modified = True
            
            # Supprimer character et position des dialogues individuels
            for dialogue in dialogues:
                if isinstance(dialogue, dict):
                    if "character" in dialogue:
                        del dialogue["character"]
                        modified = True
                    if "position" in dialogue:
                        del dialogue["position"]
                        modified = True
    
    if modified:
        # Écrire le fichier modifié
        with open(file_path, 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
        print(f"  OK {file_path} simplifie")
        return True
    else:
        print(f"  SKIP {file_path} deja simplifie ou pas de changement")
        return False

def main():
    """Fonction principale"""
    script_dir = Path(__file__).parent
    project_root = script_dir.parent
    conversations_dir = project_root / "assets" / "conversations"
    
    if not conversations_dir.exists():
        print(f"Erreur: Le repertoire {conversations_dir} n'existe pas")
        sys.exit(1)
    
    # Simplifier tous les fichiers JSON
    json_files = list(conversations_dir.glob("*.json"))
    simplified_count = 0
    
    for json_file in json_files:
        try:
            if simplify_file(json_file):
                simplified_count += 1
        except Exception as e:
            print(f"  ERROR lors de la simplification de {json_file.name}: {e}")
    
    print(f"\nSimplification terminee: {simplified_count} fichiers modifies")

if __name__ == "__main__":
    main()

