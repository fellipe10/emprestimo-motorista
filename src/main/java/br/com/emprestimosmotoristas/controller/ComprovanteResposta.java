package br.com.emprestimosmotoristas.controller;

import br.com.emprestimosmotoristas.entity.Pagamento;
import br.com.emprestimosmotoristas.service.ComprovanteStorageService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/** Monta a resposta HTTP de download/visualização de um comprovante. */
final class ComprovanteResposta {
    
    private ComprovanteResposta() {}
    
    /**
     * @param baixar true = força o download ("Salvar como"); false = abre no navegador.
     */
    static ResponseEntity<Resource> montar(Pagamento p, ComprovanteStorageService storage, boolean baixar) {
        Resource arquivo = storage.carregar(p.getComprovanteArquivo());
        String nome = "pagamento-" + p.getId() + "_" + p.getComprovanteNome();
        ContentDisposition disposicao = (baixar ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(nome, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                             .contentType(MediaType.parseMediaType(p.getComprovanteTipo()))
                             .header(HttpHeaders.CONTENT_DISPOSITION, disposicao.toString())
                             .header("X-Content-Type-Options", "nosniff")
                             .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                             .body(arquivo);
    }
}
