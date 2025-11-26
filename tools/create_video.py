#!/usr/bin/env python3
"""
Script générique pour créer une vidéo MP4 à partir d'images
- Crée une vidéo à 16 images par seconde (par défaut)
- Utilise imageio pour la conversion
"""

import os
import sys
from pathlib import Path

try:
    import imageio.v2 as imageio
    # imageio-ffmpeg est utilisé automatiquement par imageio
except ImportError:
    print("Erreur: imageio n'est pas installé")
    print("Installez-le avec: pip install imageio imageio-ffmpeg")
    exit(1)

def create_video(source_dir_path, pattern="*.png", output_name=None, fps=16):
    """
    Crée une vidéo MP4 à partir d'images dans un répertoire
    
    Args:
        source_dir_path: Chemin du répertoire source
        pattern: Pattern pour les fichiers images (par défaut "*.png")
        output_name: Nom du fichier de sortie (par défaut: nom du répertoire + .mp4)
        fps: Images par seconde (par défaut: 16)
    """
    # Chemin du répertoire source
    source_dir = Path(source_dir_path)
    
    if not source_dir.exists():
        print(f"Erreur: Le répertoire {source_dir} n'existe pas")
        return False
    
    # Nom du fichier de sortie
    if output_name is None:
        output_name = source_dir.name + ".mp4"
    output_video = source_dir / output_name
    
    # Récupérer toutes les images triées
    image_files = sorted(source_dir.glob(pattern))
    
    if not image_files:
        print(f"Erreur: Aucune image trouvée dans {source_dir} avec le pattern {pattern}")
        return False
    
    print(f"Trouvé {len(image_files)} images")
    print(f"Création de la vidéo: {output_video}")
    print(f"Frame rate: {fps} fps")
    print()
    
    try:
        # Créer le writer vidéo
        writer = imageio.get_writer(
            str(output_video),
            fps=fps,
            codec='libx264',
            quality=8,
            pixelformat='yuv420p'
        )
        
        # Ajouter chaque image à la vidéo
        for i, image_file in enumerate(image_files):
            if (i + 1) % 10 == 0 or i == 0:
                print(f"  Traitement de l'image {i + 1}/{len(image_files)}: {image_file.name}")
            image = imageio.imread(str(image_file))
            writer.append_data(image)
        
        writer.close()
        
        print()
        print("Vidéo créée avec succès!")
        print(f"Fichier: {output_video}")
        print(f"Taille: {output_video.stat().st_size / (1024*1024):.2f} MB")
        return True
        
    except Exception as e:
        print(f"Erreur lors de la création de la vidéo: {e}")
        import traceback
        traceback.print_exc()
        return False

if __name__ == "__main__":
    if len(sys.argv) > 1:
        # Utiliser le répertoire passé en argument
        source_dir = sys.argv[1]
        pattern = sys.argv[2] if len(sys.argv) > 2 else "*.png"
    else:
        # Utiliser le répertoire magritte par défaut
        source_dir = r"C:\Users\bhrou\git\java-games\calendar\resources\images\end\magritte"
        pattern = "magritte_*.png"
    
    create_video(source_dir, pattern)

