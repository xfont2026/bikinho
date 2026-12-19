package br.com.bikinho.api.arquivos;

import br.com.bikinho.api.comum.ApiException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Set;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * Toda foto é decodificada e regravada como JPEG: some o EXIF (localização do GPS, modelo do celular), some qualquer
 * coisa escondida no arquivo, e o tamanho fica sob controle. Os clientes já mandam a foto reduzida e na posição certa.
 */
final class Imagens {

    /** Teto de pixels antes de decodificar: impede "bomba" de descompressão (imagem pequena em bytes e gigante em pixels). */
    private static final long MAX_PIXELS = 40_000_000L;
    private static final Set<String> FORMATOS = Set.of("jpeg", "jpg", "png");

    record Imagem(byte[] jpeg, int largura, int altura) {}

    private Imagens() {}

    static Imagem processar(byte[] dados, int maxLado) {
        BufferedImage original = ler(dados);
        int w = original.getWidth(), h = original.getHeight();
        double escala = Math.min(1.0, (double) maxLado / Math.max(w, h));
        int nw = Math.max(1, (int) Math.round(w * escala)), nh = Math.max(1, (int) Math.round(h * escala));
        BufferedImage saida = reduzir(original, nw, nh);
        return new Imagem(jpeg(saida), nw, nh);
    }

    private static BufferedImage ler(byte[] dados) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(dados))) {
            Iterator<ImageReader> leitores = in == null ? null : ImageIO.getImageReaders(in);
            if (leitores == null || !leitores.hasNext()) throw invalida();
            ImageReader r = leitores.next();
            try {
                if (!FORMATOS.contains(r.getFormatName().toLowerCase())) throw invalida();
                r.setInput(in, true, true);
                long pixels = (long) r.getWidth(0) * r.getHeight(0);
                if (pixels > MAX_PIXELS) {
                    throw ApiException.invalido("imagem_grande_demais", "Essa foto é grande demais. Envie uma de até 40 megapixels.");
                }
                BufferedImage img = r.read(0);
                if (img == null) throw invalida();
                return img;
            } finally {
                r.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ApiException a) throw a;
            throw invalida();
        }
    }

    /** Reduz pela metade enquanto der (fica mais nítido que um salto só) e pinta fundo branco por baixo de PNG transparente. */
    private static BufferedImage reduzir(BufferedImage img, int nw, int nh) {
        BufferedImage atual = img;
        int w = img.getWidth(), h = img.getHeight();
        do {
            w = Math.max(nw, w / 2);
            h = Math.max(nh, h / 2);
            if (atual != img || w != nw || h != nh || atual.getType() != BufferedImage.TYPE_INT_RGB) {
                BufferedImage prox = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = prox.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, w, h);
                g.drawImage(atual, 0, 0, w, h, null);
                g.dispose();
                atual = prox;
            }
        } while (w != nw || h != nh);
        return atual;
    }

    private static byte[] jpeg(BufferedImage img) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        var saida = new ByteArrayOutputStream();
        try (var out = new MemoryCacheImageOutputStream(saida)) {
            writer.setOutput(out);
            ImageWriteParam p = writer.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(0.85f);
            writer.write(null, new IIOImage(img, null, null), p);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao gravar JPEG", e);
        } finally {
            writer.dispose();
        }
        return saida.toByteArray();
    }

    private static ApiException invalida() {
        return ApiException.invalido("imagem_invalida", "Não deu para abrir essa imagem. Envie uma foto em JPG ou PNG.");
    }
}
