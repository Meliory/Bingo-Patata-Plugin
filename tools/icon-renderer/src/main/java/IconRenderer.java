import dev.simplified.image.ImageFactory;
import dev.simplified.image.ImageFormat;
import lib.minecraft.renderer.ItemRenderer;
import lib.minecraft.renderer.call.request.ItemOptions;
import lib.minecraft.renderer.call.request.OutputOptions;
import lib.minecraft.renderer.call.result.RenderResult;
import lib.minecraft.renderer.content.client.ClientAcquisition;
import lib.minecraft.renderer.content.client.ClientOptions;
import lib.minecraft.renderer.content.index.RendererContext;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Renderiza los iconos de inventario (bloques en isométrico, ítems planos) de una versión
 * de Minecraft y los guarda como textures/font/<item>.png del resource pack.
 *
 * Uso: gradlew -p tools/icon-renderer run --args="<version> <carpeta salida> [tamaño] [--overwrite] [item ...]"
 * Por defecto solo escribe los PNG que no existen, para no pisar texturas retocadas a mano.
 */
public class IconRenderer {

    public static void main(String[] rawArgs) {
        List<String> argList = new ArrayList<>(Arrays.asList(rawArgs));
        boolean overwrite = argList.remove("--overwrite");
        String[] args = argList.toArray(String[]::new);
        if (args.length < 2) {
            System.err.println("Uso: <version> <carpeta salida> [tamaño=32] [--overwrite] [item ...]");
            System.exit(1);
        }
        String version = args[0];
        File outDir = new File(args[1]);
        int size = args.length > 2 ? Integer.parseInt(args[2]) : 32;
        outDir.mkdirs();

        ClientOptions client = ClientOptions.builder()
                .version(version)
                .cacheRoot(new File("cache"))
                .build();
        RendererContext ctx = RendererContext.load(ClientAcquisition.acquire(client));
        ItemRenderer renderer = new ItemRenderer(ctx);
        OutputOptions output = OutputOptions.builder().canvasSize(size).build();

        List<String> ids = args.length > 3
                ? Arrays.asList(args).subList(3, args.length)
                : itemIdsFromJar(ClientAcquisition.downloadJarToCache(client));

        int ok = 0, skipped = 0;
        List<String> failed = new ArrayList<>();
        List<String> substituted = new ArrayList<>();
        for (String raw : ids) {
            String id = raw.contains(":") ? raw : "minecraft:" + raw;
            String name = id.substring(id.indexOf(':') + 1);
            File target = new File(outDir, name + ".png");
            if (!overwrite && target.exists()) { skipped++; continue; }
            try {
                RenderResult result = renderer.render(ItemOptions.builder()
                        .itemId(id)
                        .type(ItemOptions.Type.GUI_ICON)
                        .output(output)
                        .build());
                ImageFactory.toFile(result.image(), ImageFormat.PNG, target);
                if (result.substituted()) substituted.add(name);
                ok++;
            } catch (Exception e) {
                failed.add(name + " (" + e.getClass().getSimpleName() + ": " + e.getMessage() + ")");
            }
        }

        System.out.println("Renderizados: " + ok + "/" + ids.size() + " (ya existían: " + skipped + ") en " + outDir.getAbsolutePath());
        if (!substituted.isEmpty()) System.out.println("Con sustituciones (revisar): " + substituted);
        if (!failed.isEmpty()) {
            System.out.println("Fallidos:");
            failed.forEach(f -> System.out.println("  " + f));
        }
    }

    /** Ítems reales de la versión: un assets/minecraft/items/<id>.json por ítem. */
    private static List<String> itemIdsFromJar(Path jar) {
        String prefix = "assets/minecraft/items/";
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            return zip.stream()
                    .map(ZipEntry::getName)
                    .filter(n -> n.startsWith(prefix) && n.endsWith(".json"))
                    .map(n -> n.substring(prefix.length(), n.length() - 5))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
