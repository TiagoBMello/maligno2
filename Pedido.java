public class Pedido extends Comunicado {
    private static final long serialVersionUID = 1L;

    private final byte[] numeros;

    public Pedido(byte[] numeros) {
        this.numeros = numeros;
    }

    public byte[] getNumeros() {
        return this.numeros;
    }
}
