import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Run from the project root with Java 17. Mix existing citizen heads with the medic's uniform. */
class MedicFaces {
    public static void main(String[] args) throws Exception {
        Path root = Path.of("src/main/resources/assets/maniaccity/textures/entity");
        String[] people = {"european_middle_1","asian_middle_2","black_middle_3","european_poor_4",
                           "asian_rich_5","black_poor_6","european_rich_3","black_rich_4"};
        for (int i=0; i<people.length; i++) {
            BufferedImage uniform = ImageIO.read(root.resolve("citizen/medic.png").toFile());
            BufferedImage head = ImageIO.read(root.resolve("npc/"+people[i]+".png").toFile());
            for (int x=0;x<64;x++) for (int y=0;y<16;y++) uniform.setRGB(x,y,head.getRGB(x,y));
            ImageIO.write(uniform,"png",root.resolve("citizen/medic_"+i+".png").toFile());
        }
    }
}
