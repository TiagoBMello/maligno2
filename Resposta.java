public class Resposta extends Comunicado {
    private static final long serialVersionUID = 1L;

    private final byte[] numerosOrdenados;

    public Resposta(byte[] numerosOrdenados) {
        this.numerosOrdenados = numerosOrdenados;
    }

    public byte[] getNumerosOrdenados() {
        return this.numerosOrdenados;
    }
}
