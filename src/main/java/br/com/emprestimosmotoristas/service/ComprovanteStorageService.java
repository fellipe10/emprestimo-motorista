package br.com.emprestimosmotoristas.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;

/**
 * Guarda os comprovantes de pagamento no DISCO do servidor (fora do banco).
 *
 * Pasta configurável em app.comprovantes.diretorio (variável COMPROVANTES_DIR).
 * Estrutura: <pasta>/2026/10/<uuid>.pdf — o nome original do arquivo fica só no banco.
 *
 * Segurança:
 *  - aceita só JPG, PNG e PDF, conferindo o CONTEÚDO do arquivo (assinatura/"magic bytes"),
 *    não apenas a extensão — um .exe renomeado para .jpg é recusado;
 *  - limite de tamanho (padrão 5 MB);
 *  - o arquivo é salvo com nome aleatório, então ninguém adivinha o caminho.
 */
@Slf4j
@Service
public class ComprovanteStorageService {

    /** Tipo de arquivo aceito: conteúdo detectado → extensão e content-type. */
    public enum Tipo {
        JPG("jpg", "image/jpeg"),
        PNG("png", "image/png"),
        PDF("pdf", "application/pdf");

        public final String extensao;
        public final String contentType;

        Tipo(String extensao, String contentType) {
            this.extensao = extensao;
            this.contentType = contentType;
        }
    }

    /** Resultado do armazenamento, para gravar no Pagamento. */
    public record ArquivoSalvo(String caminhoRelativo, String nomeOriginal, String contentType, long tamanho) {}

    private final Path raiz;
    private final long tamanhoMaximo;

    public ComprovanteStorageService(
            @Value("${app.comprovantes.diretorio:./comprovantes}") String diretorio,
            @Value("${app.comprovantes.tamanho-maximo-mb:5}") int tamanhoMaximoMb) {
        this.raiz = Path.of(diretorio).toAbsolutePath().normalize();
        this.tamanhoMaximo = tamanhoMaximoMb * 1024L * 1024L;
        try {
            Files.createDirectories(raiz);
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível criar a pasta de comprovantes: " + raiz, e);
        }
        log.info("Comprovantes serão salvos em: {}", raiz);
    }

    public long getTamanhoMaximoMb() {
        return tamanhoMaximo / (1024 * 1024);
    }

    /** Valida e salva o arquivo. Lança RuntimeException com mensagem amigável se for inválido. */
    public ArquivoSalvo salvar(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RuntimeException("Anexe o comprovante do pagamento (foto ou PDF).");
        }
        if (arquivo.getSize() > tamanhoMaximo) {
            throw new RuntimeException("O comprovante passa de " + getTamanhoMaximoMb() + " MB. Envie um arquivo menor.");
        }

        Tipo tipo = detectarTipo(arquivo);
        if (tipo == null) {
            throw new RuntimeException("Formato não aceito. Envie o comprovante em JPG, PNG ou PDF.");
        }

        LocalDate hoje = LocalDate.now();
        String relativo = String.format("%d/%02d/%s.%s",
                                        hoje.getYear(), hoje.getMonthValue(), UUID.randomUUID(), tipo.extensao);
        Path destino = resolverSeguro(relativo);
        try {
            Files.createDirectories(destino.getParent());
            try (InputStream in = arquivo.getInputStream()) {
                Files.copy(in, destino, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            log.error("Falha ao salvar comprovante em {}", destino, e);
            throw new RuntimeException("Não foi possível salvar o comprovante. Tente novamente.");
        }

        return new ArquivoSalvo(relativo, limparNome(arquivo.getOriginalFilename(), tipo), tipo.contentType, arquivo.getSize());
    }

    /** Abre o arquivo salvo para download. */
    public Resource carregar(String caminhoRelativo) {
        Path p = resolverSeguro(caminhoRelativo);
        if (!Files.isRegularFile(p)) {
            throw new RuntimeException("Arquivo do comprovante não encontrado no servidor.");
        }
        return new PathResource(p);
    }

    /** Apaga o arquivo (usado só se a gravação do pagamento falhar depois do upload). */
    public void apagarSilenciosamente(String caminhoRelativo) {
        try {
            Files.deleteIfExists(resolverSeguro(caminhoRelativo));
        } catch (Exception e) {
            log.warn("Não foi possível apagar comprovante órfão {}", caminhoRelativo);
        }
    }

    // ── Ajudantes ────────────────────────────────────────────────

    /** Detecta o tipo pelo conteúdo (primeiros bytes), ignorando a extensão enviada. */
    static Tipo detectarTipo(MultipartFile arquivo) {
        byte[] cab = new byte[8];
        int lidos;
        try (InputStream in = arquivo.getInputStream()) {
            lidos = in.readNBytes(cab, 0, cab.length);
        } catch (IOException e) {
            return null;
        }
        if (lidos >= 3 && (cab[0] & 0xFF) == 0xFF && (cab[1] & 0xFF) == 0xD8 && (cab[2] & 0xFF) == 0xFF) {
            return Tipo.JPG;
        }
        if (lidos >= 8 && Arrays.equals(Arrays.copyOf(cab, 8),
                                        new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})) {
            return Tipo.PNG;
        }
        if (lidos >= 5 && cab[0] == '%' && cab[1] == 'P' && cab[2] == 'D' && cab[3] == 'F' && cab[4] == '-') {
            return Tipo.PDF;
        }
        return null;
    }

    /** Impede "../" no caminho: o arquivo tem que ficar dentro da pasta de comprovantes. */
    private Path resolverSeguro(String relativo) {
        Path p = raiz.resolve(relativo).normalize();
        if (!p.startsWith(raiz)) {
            throw new SecurityException("Caminho de arquivo inválido.");
        }
        return p;
    }

    /** Nome original só para exibição/download: sem caminho, sem caracteres estranhos. */
    private static String limparNome(String original, Tipo tipo) {
        String nome = original == null ? "" : original.replace('\\', '/');
        nome = nome.substring(nome.lastIndexOf('/') + 1);
        nome = nome.replaceAll("[^\\p{L}\\p{N}._ -]", "_").trim();
        if (nome.isEmpty()) nome = "comprovante." + tipo.extensao;
        if (nome.length() > 120) nome = nome.substring(nome.length() - 120);
        return nome;
    }
}
