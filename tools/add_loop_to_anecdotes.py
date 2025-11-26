#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Script pour ajouter "loop": true aux séquences anecdotes dans les fichiers JSON
"""

import json
import os
import glob

def add_loop_to_anecdotes(json_file_path):
    """Ajoute loop: true à la séquence anecdotes si elle existe"""
    try:
        with open(json_file_path, 'r', encoding='utf-8') as f:
            data = json.load(f)
        
        modified = False
        
        # Vérifier si la séquence anecdotes existe
        if 'anecdotes' in data:
            anecdotes = data['anecdotes']
            # Ajouter loop: true si pas déjà présent
            if 'loop' not in anecdotes:
                anecdotes['loop'] = True
                modified = True
                print(f"  Ajouté 'loop: true' à {json_file_path}")
            elif anecdotes.get('loop') != True:
                anecdotes['loop'] = True
                modified = True
                print(f"  Modifié 'loop' à true dans {json_file_path}")
        
        if modified:
            # Réécrire le fichier avec l'ordre des clés préservé
            with open(json_file_path, 'w', encoding='utf-8') as f:
                json.dump(data, f, ensure_ascii=False, indent=2)
            return True
        
        return False
        
    except Exception as e:
        print(f"  Erreur lors du traitement de {json_file_path}: {e}")
        return False

def main():
    # Trouver tous les fichiers JSON dans assets/conversations
    conversations_dir = 'assets/conversations'
    json_files = glob.glob(os.path.join(conversations_dir, '*.json'))
    
    if not json_files:
        print(f"Aucun fichier JSON trouvé dans {conversations_dir}")
        return
    
    print(f"Traitement de {len(json_files)} fichiers...")
    
    modified_count = 0
    for json_file in sorted(json_files):
        if add_loop_to_anecdotes(json_file):
            modified_count += 1
    
    print(f"\nTerminé: {modified_count} fichier(s) modifié(s)")

if __name__ == '__main__':
    main()

