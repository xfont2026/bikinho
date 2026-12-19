package br.com.bikinho.api.arquivos;

/** FOTO e PORTFOLIO aparecem para qualquer um com o id; CERTIFICADO só para o dono e o suporte. */
public enum TipoArquivo {
    FOTO(800, 1),
    PORTFOLIO(1600, 12),
    CERTIFICADO(2000, 10);

    final int maxLado;
    public final int maximo;

    TipoArquivo(int maxLado, int maximo) {
        this.maxLado = maxLado;
        this.maximo = maximo;
    }

    public boolean publico() {
        return this != CERTIFICADO;
    }
}
