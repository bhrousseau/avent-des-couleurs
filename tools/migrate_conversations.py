#!/usr/bin/env python3
"""
Script de migration des fichiers de conversation vers le nouveau format
Convertit les anciens fichiers avec victory/anecdotes vers le nouveau format avec autoAdvance et animations
"""

import json
import os
import sys
from pathlib import Path

# Configuration des animations par défaut
VICTORY_ANIMATIONS = {
    "start": "clap",
    "loop": ["talk 1", "talk 2"],
    "end": {
        "name": "talk start",
        "reverse": True,
        "startFrame": 20
    }
}

ANECDOTES_ANIMATIONS = {
    "start": "talk start",
    "loop": ["talk 1", "talk 2"],
    "end": {
        "name": "talk start",
        "reverse": True,
        "startFrame": 20
    }
}

def migrate_file(file_path):
    """Migre un fichier de conversation vers le nouveau format"""
    print(f"Migration de {file_path}...")
    
    with open(file_path, 'r', encoding='utf-8') as f:
        data = json.load(f)
    
    new_data = {}
    
    # Migrer victory
    if "victory" in data:
        victory_data = data["victory"]
        if isinstance(victory_data, dict) and "phrases" in victory_data:
            new_data["victory"] = {
                "autoAdvance": True,
                "animations": VICTORY_ANIMATIONS,
                "dialogues": [
                    {
                        "character": "master",
                        "position": "left",
                        "phrases": victory_data["phrases"]
                    }
                ]
            }
    
    # Migrer anecdotes
    if "anecdotes" in data:
        anecdotes_data = data["anecdotes"]
        if isinstance(anecdotes_data, list):
            dialogues = []
            for anecdote in anecdotes_data:
                if isinstance(anecdote, dict) and "phrases" in anecdote:
                    dialogues.append({
                        "character": "master",
                        "position": "left",
                        "phrases": anecdote["phrases"]
                    })
            
            if dialogues:
                new_data["anecdotes"] = {
                    "autoAdvance": False,
                    "animations": ANECDOTES_ANIMATIONS,
                    "dialogues": dialogues
                }
    
    # Écrire le nouveau fichier
    with open(file_path, 'w', encoding='utf-8') as f:
        json.dump(new_data, f, ensure_ascii=False, indent=2)
    
    victory_count = len(new_data.get('victory', {}).get('dialogues', []))
    anecdotes_count = len(new_data.get('anecdotes', {}).get('dialogues', []))
    print(f"  OK {file_path} migre ({victory_count} victory, {anecdotes_count} anecdotes)")

def main():
    """Fonction principale"""
    # Déterminer le répertoire de base
    script_dir = Path(__file__).parent
    project_root = script_dir.parent
    conversations_dir = project_root / "assets" / "conversations"
    
    if not conversations_dir.exists():
        print(f"Erreur: Le répertoire {conversations_dir} n'existe pas")
        sys.exit(1)
    
    # Liste des fichiers déjà migrés (à exclure)
    already_migrated = {"intro.json", "kiss.json", "scapigliata.json", "le_desespere.json"}
    
    # Migrer tous les fichiers JSON
    json_files = list(conversations_dir.glob("*.json"))
    migrated_count = 0
    
    for json_file in json_files:
        if json_file.name in already_migrated:
            print(f"  SKIP {json_file.name} deja migre, ignore")
            continue
        
        try:
            migrate_file(json_file)
            migrated_count += 1
        except Exception as e:
            print(f"  ERROR lors de la migration de {json_file.name}: {e}")
    
    print(f"\nMigration terminée: {migrated_count} fichiers migrés")

if __name__ == "__main__":
    main()

