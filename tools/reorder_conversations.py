#!/usr/bin/env python3
"""
Script pour réorganiser les fichiers de conversation : placer character et position avant animations
"""

import json
import os
import sys
from pathlib import Path

def reorder_file(file_path):
    """Réorganise un fichier de conversation"""
    print(f"Réorganisation de {file_path}...")
    
    with open(file_path, 'r', encoding='utf-8') as f:
        data = json.load(f)
    
    modified = False
    
    # Traiter chaque séquence (victory, anecdotes, intro, etc.)
    for sequence_name, sequence_data in data.items():
        if not isinstance(sequence_data, dict):
            continue
        
        # Créer un nouvel ordre : character, position, autoAdvance, animations, dialogues
        new_sequence = {}
        
        # Ajouter character et position en premier (s'ils existent)
        if "character" in sequence_data:
            new_sequence["character"] = sequence_data["character"]
        if "position" in sequence_data:
            new_sequence["position"] = sequence_data["position"]
        
        # Ajouter autoAdvance (s'il existe)
        if "autoAdvance" in sequence_data:
            new_sequence["autoAdvance"] = sequence_data["autoAdvance"]
        
        # Ajouter animations (s'il existe)
        if "animations" in sequence_data:
            new_sequence["animations"] = sequence_data["animations"]
        
        # Ajouter dialogues (s'il existe)
        if "dialogues" in sequence_data:
            new_sequence["dialogues"] = sequence_data["dialogues"]
        
        # Vérifier si l'ordre a changé
        if list(new_sequence.keys()) != list(sequence_data.keys()):
            data[sequence_name] = new_sequence
            modified = True
    
    if modified:
        # Écrire le fichier modifié
        with open(file_path, 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
        print(f"  OK {file_path} réorganisé")
        return True
    else:
        print(f"  SKIP {file_path} déjà dans le bon ordre")
        return False

def main():
    """Fonction principale"""
    script_dir = Path(__file__).parent
    project_root = script_dir.parent
    conversations_dir = project_root / "assets" / "conversations"
    
    if not conversations_dir.exists():
        print(f"Erreur: Le repertoire {conversations_dir} n'existe pas")
        sys.exit(1)
    
    # Réorganiser tous les fichiers JSON
    json_files = list(conversations_dir.glob("*.json"))
    reordered_count = 0
    
    for json_file in json_files:
        try:
            if reorder_file(json_file):
                reordered_count += 1
        except Exception as e:
            print(f"  ERROR lors de la réorganisation de {json_file.name}: {e}")
    
    print(f"\nRéorganisation terminee: {reordered_count} fichiers modifies")

if __name__ == "__main__":
    main()

