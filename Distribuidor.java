import java.io.*;
import java.net.*;
import java.util.*;

public class Distribuidor
{
    // IPs dos Receptores
    private static final String[] IPS = {
        "127.0.0.1",       // sua máquina
        "172.16.228.146",  // amigo 1
        "172.16.228.145"   // amigo 2
    };

    private static final int PORTA = 12345;

    // ================= CANAL D <-> R (SOCKET TCP) =================

    static class Canal {
        final String ip;
        final int porta;
        Socket s;
        ObjectOutputStream out;
        ObjectInputStream  in;

        Canal(String ip,int porta){this.ip=ip; this.porta=porta;}

        void conectar() throws IOException {
            System.out.println("[D] Tentando conectar a " + ip + ":" + porta + " ...");
            s = new Socket();
            s.connect(new InetSocketAddress(ip, porta), 5000);
            s.setSoTimeout(15000);
            out = new ObjectOutputStream(s.getOutputStream());
            out.flush();
            in  = new ObjectInputStream(s.getInputStream());
            System.out.println("[D] Conectado com sucesso a " + ip + ":" + porta);
        }

        void enviar(Object o) throws IOException {
            out.writeObject(o);
            out.flush();
        }

        Object receber() throws IOException, ClassNotFoundException {
            return in.readObject();
        }

        void fechar(){
            try{if(out!=null)out.close();}catch(Exception ignored){}
            try{if(in!=null) in.close();}catch(Exception ignored){}
            try{if(s!=null)  s.close();}catch(Exception ignored){}
        }
    }

    // ============== DIVISÃO DO VETOR EM PARTES ===================

    static List<byte[]> dividir(byte[] v, int partes) {
        int n=v.length, base=n/partes, resto=n%partes, ini=0;
        List<byte[]> ret = new ArrayList<>(partes);
        for (int i=0;i<partes;i++) {
            int tam = base + (i<resto?1:0);
            byte[] fatia = new byte[tam];
            System.arraycopy(v, ini, fatia, 0, tam);
            ret.add(fatia);
            ini += tam;
        }
        return ret;
    }

    // ================ MERGE SORT SEQUENCIAL LOCAL ================

    private static void mergeSort(byte[] v)
    {
        if (v.length <= 1) return;
        byte[] aux = new byte[v.length];
        mergeSortRec(v, 0, v.length - 1, aux);
    }

    private static void mergeSortRec(byte[] v, int ini, int fim, byte[] aux)
    {
        if (ini >= fim) return;
        int meio = (ini + fim) / 2;
        mergeSortRec(v, ini, meio, aux);
        mergeSortRec(v, meio + 1, fim, aux);
        merge(v, ini, meio, fim, aux);
    }

    private static void merge(byte[] v, int ini, int meio, int fim, byte[] aux)
    {
        for (int i = ini; i <= fim; i++)
            aux[i] = v[i];

        int i = ini;
        int j = meio + 1;
        int k = ini;

        while (i <= meio && j <= fim)
        {
            if (aux[i] <= aux[j])
                v[k++] = aux[i++];
            else
                v[k++] = aux[j++];
        }

        while (i <= meio)
            v[k++] = aux[i++];

        while (j <= fim)
            v[k++] = aux[j++];
    }

    // ============ MERGE DE DOIS VETORES ORDENADOS ================
    // Recebe dois vetores ordenados e Retorna um vetor único ordenado contendo todos os elementos de ambos
    private static byte[] mergeTwo(byte[] a, byte[] b)
    {
        byte[] r = new byte[a.length + b.length];
        int i=0, j=0, k=0;
        while (i < a.length && j < b.length)
        {
            if (a[i] <= b[j]) r[k++] = a[i++];
            else              r[k++] = b[j++];
        }
        while (i < a.length) r[k++] = a[i++];
        while (j < b.length) r[k++] = b[j++];
        return r;
    }
    // MERGE FINAL
    // Faz merge dois a dois até virar um vetor ordenado final.
    private static byte[] mergeAll(List<byte[]> partes)
    {
        if (partes.isEmpty()) return new byte[0];
        byte[] r = partes.get(0);
        for (int i=1;i<partes.size();i++)
            r = mergeTwo(r, partes.get(i));
        return r;
    }

    // ======================== MAIN D =============================

    public static void main(String[] args) throws Exception
    {
        Scanner sc = new Scanner(System.in);

        System.out.println("=== DISTRIBUIDOR - TRABALHO 2 (ORDENACAO) ===");
        System.out.print("Tamanho do vetor: ");
        int tamanho = Integer.parseInt(sc.nextLine().trim());

        System.out.print("Quantos elementos do vetor ordenado deseja imprimir (0 = nenhum): ");
        int nPrint = Integer.parseInt(sc.nextLine().trim());

        System.out.println();
        System.out.println("=== CONFIGURACAO ===");
        System.out.println("Tamanho do vetor: " + tamanho);
        System.out.println("Quantidade de Receptores (R) configurados: " + IPS.length);
        System.out.println("====================");
        System.out.println();

        // 1) GERA VETOR ALEATÓRIO [-100..100]
        byte[] vetor = new byte[tamanho];
        Random r = new Random();
        for (int i=0;i<tamanho;i++)
            vetor[i] = (byte)(r.nextInt(201) - 100);

        // cópia para ordenação sequencial local
        byte[] vetorSequencial = Arrays.copyOf(vetor, vetor.length);

        // 2) CONEXÕES COM OS RECEPTOrES
        System.out.println("=== CONEXOES COM R ===");
        List<Canal> canais = new ArrayList<>();
        int totalR = IPS.length;
        for (int i=0;i<IPS.length;i++)
        {
            String ip = IPS[i];
            System.out.printf("[D] [%d/%d] ", i+1, totalR);
            Canal c = new Canal(ip, PORTA);
            try {
                c.conectar();          // já imprime Tentando / Conectado
                canais.add(c);
            } catch (IOException e) {
                System.out.println("[D] Falha ao conectar em " + ip + ":" + PORTA +
                                   " -> " + e.getClass().getSimpleName());
            }
        }
        System.out.println();
        System.out.printf("[D] Receptores ativos: %d de %d%n%n", canais.size(), totalR);

        if (canais.isEmpty()) {
            System.err.println("[D] Nao foi possivel conectar a nenhum Receptor.");
            return;
        }

        // 3) DIVIDE VETOR EM PARTES E ENVIA PARA CADA R (PARALELISMO NO D)
        List<byte[]> partes = dividir(vetor, canais.size());
        List<byte[]> partesOrdenadas = Collections.synchronizedList(new ArrayList<>());

        long t0Distribuido = System.currentTimeMillis();

        // Cria threads: uma thread para cada Receptor que estiver conectado
        Thread[] ts = new Thread[canais.size()];
        for (int i=0;i<canais.size();i++)
        {
            final int idx = i;
            ts[i] = new Thread(() -> {
                Canal canal = canais.get(idx);
                byte[] fatia = partes.get(idx);
                try {
                    canal.enviar(new Pedido(fatia));
                    Object obj = canal.receber();
                    if (obj instanceof Resposta) {
                        byte[] ord = ((Resposta)obj).getNumerosOrdenados();
                        partesOrdenadas.add(ord);
                    } else {
                        System.err.println("[D] Objeto inesperado de "+canal.ip+": "+obj);
                    }
                } catch (Exception e) {
                    System.err.println("[D] Erro com "+canal.ip+": "+e);
                }
            }, "D-Para-"+i);
            ts[i].start(); // PARALELISMO: uma thread por Receptor
        }
        //join
        for (Thread t : ts)
            try { t.join(); } catch (InterruptedException ignored) {}

        if (partesOrdenadas.isEmpty()) {
            System.err.println("[D] Nenhuma parte ordenada recebida.");
            return;
        }

        // 4) MERGE DAS PARTES ORDENADAS VINDAS DOS R
        byte[] vetorOrdenadoDistribuido = mergeAll(partesOrdenadas);
        long t1Distribuido = System.currentTimeMillis();

        // 5) ORDENACAO SEQUENCIAL LOCAL PARA COMPARAÇÃO
        long t0Seq = System.currentTimeMillis();
        mergeSort(vetorSequencial);
        long t1Seq = System.currentTimeMillis();

        boolean iguais = Arrays.equals(vetorOrdenadoDistribuido, vetorSequencial);

        System.out.println("=== RESUMO DA EXECUCAO ===");
        System.out.printf("[D] Receptores ativos: %d de %d%n", canais.size(), totalR);
        System.out.printf("[D] Tempo distribuido: %.3f s%n",
                (t1Distribuido - t0Distribuido)/1000.0);
        System.out.printf("[D] Tempo sequencial: %.3f s%n",
                (t1Seq - t0Seq)/1000.0);
        System.out.println("[D] Vetores iguais? " + (iguais ? "SIM" : "NAO"));

        // 6) IMPRIME PRIMEIROS N ELEMENTOS DO VETOR ORDENADO
        if (nPrint > 0) {
            int limite = Math.min(nPrint, vetorOrdenadoDistribuido.length);
            System.out.print("[D] Vetor ordenado (primeiros "+limite+"): [");
            for (int i=0;i<limite;i++) {
                System.out.print(vetorOrdenadoDistribuido[i]);
                if (i < limite-1) System.out.print(", ");
            }
            System.out.println("]");
        }

        // 7) ENVIA COMUNICADOENCERRAMENTO E FECHA CONEXÕES
        for (Canal c : canais) {
            try {
                c.enviar(new ComunicadoEncerramento());
            } catch (Exception ignored) {}
            c.fechar();
        }
    }
}
