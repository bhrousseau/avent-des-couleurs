#!/usr/bin/env python3
"""
Script pour créer une vidéo MP4 à partir des images monalisa3
- Crée une vidéo à 25 images par seconde
- Utilise imageio pour la conversion
"""

import os
from pathlib import Path

try:
    import imageio.v2 as imageio
    # imageio-ffmpeg est utilisé automatiquement par imageio
except ImportError:
    print("Erreur: imageio n'est pas installé")
    print("Installez-le avec: pip install imageio imageio-ffmpeg")
    exit(1)

def create_video():
    # Chemin du répertoire source
    source_dir = Path(r"C:\Users\bhrou\git\java-games\calendar\resources\images\end\monalisa3")
    
    # Chemin de sortie de la vidéo
    output_video = source_dir / "monalisa3.mp4"
    
    if not source_dir.exists():
        print(f"Erreur: Le répertoire {source_dir} n'existe pas")
        return
    
    # Récupérer toutes les images triées par numéro
    image_files = sorted(source_dir.glob("monalisa_*.png"))
    
    if not image_files:
        print(f"Erreur: Aucune image trouvée dans {source_dir}")
        return
    
    print(f"Trouvé {len(image_files)} images")
    print(f"Création de la vidéo: {output_video}")
    print(f"Frame rate: 25 fps")
    print()
    
    try:
        # Créer le writer vidéo
        writer = imageio.get_writer(
            str(output_video),
            fps=25,
            codec='libx264',
            quality=8,
            pixelformat='yuv420p'
        )
        
        # Ajouter chaque image à la vidéo
        for i, image_file in enumerate(image_files):
            if (i + 1) % 10 == 0:
                print(f"  Traitement de l'image {i + 1}/{len(image_files)}: {image_file.name}")
            image = imageio.imread(str(image_file))
            writer.append_data(image)
        
        writer.close()
        
        print()
        print("Vidéo créée avec succès!")
        print(f"Fichier: {output_video}")
        print(f"Taille: {output_video.stat().st_size / (1024*1024):.2f} MB")
        
    except Exception as e:
        print(f"Erreur lors de la création de la vidéo: {e}")
        import traceback
        traceback.print_exc()

if __name__ == "__main__":
    create_video()

