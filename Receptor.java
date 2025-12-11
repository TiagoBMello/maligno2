import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class Receptor
{
    // =============== MERGE SORT SEQUENCIAL ================
    // Função principal de merge sort
    private static void mergeSort(byte[] v)
    {
        if (v.length <= 1) return;
        byte[] aux = new byte[v.length];
        mergeSortRec(v, 0, v.length - 1, aux);
    }

    // Chamada recursiva: divide em duas metades
    private static void mergeSortRec(byte[] v, int ini, int fim, byte[] aux)
    {
        if (ini >= fim) return;
        int meio = (ini + fim) / 2;
        mergeSortRec(v, ini, meio, aux);
        mergeSortRec(v, meio + 1, fim, aux);
        merge(v, ini, meio, fim, aux);
    }

    // MERGE DENTRO DE UM MESMO VETOR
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

    // ====== MERGE DE DOIS VETORES ORDENADOS (A + B -> R) =========

    private static byte[] mergeTwo(byte[] a, byte[] b)
    {
        byte[] r = new byte[a.length + b.length];
        int i = 0, j = 0, k = 0;

        while (i < a.length && j < b.length)
        {
            if (a[i] <= b[j])
                r[k++] = a[i++];
            else
                r[k++] = b[j++];
        }

        while (i < a.length)
            r[k++] = a[i++];

        while (j < b.length)
            r[k++] = b[j++];

        return r;
    }

    // === PARALELISMO NO RECEPTOR: ORDENAR VETOR EM VÁRIAS THREADS

    private static byte[] ordenarParallel(byte[] nums)
    {
        int n = nums.length;
        if (n <= 1)
            return nums.clone();

        int nProc  = Math.max(1, Runtime.getRuntime().availableProcessors());
        int partes = Math.min(nProc, n); // no máximo 1 elemento por parte
        ExecutorService pool = Executors.newFixedThreadPool(partes);
        List<Future<byte[]>> futures = new ArrayList<>();

        int base  = n / partes;
        int resto = n % partes;
        int ini   = 0;

        for (int i = 0; i < partes; i++)
        {
            int tam          = base + (i < resto ? 1 : 0);
            int inicioFinal  = ini;
            int tamanhoFinal = tam;

            futures.add(pool.submit(() -> {
                byte[] fatia = new byte[tamanhoFinal];
                System.arraycopy(nums, inicioFinal, fatia, 0, tamanhoFinal);
                mergeSort(fatia); // ordenação SEQUENCIAL dentro da thread
                return fatia;
            }));

            ini += tam;
        }

        List<byte[]> partesOrdenadas = new ArrayList<>();
        try
        {
            for (Future<byte[]> f : futures)
                partesOrdenadas.add(f.get());
        }
        catch (Exception e)
        {
            System.err.println("[R] Erro ao obter resultado das threads: " + e);
        }
        finally
        {
            pool.shutdown();
        }

        byte[] resultado = partesOrdenadas.get(0);
        for (int i = 1; i < partesOrdenadas.size(); i++)
            resultado = mergeTwo(resultado, partesOrdenadas.get(i));

        return resultado;
    }

    // ===================== MAIN DO RECEPTOR ======================

    public static void main(String[] args)
    {
        int porta = 12345;
        if (args.length > 0)
        {
            try { porta = Integer.parseInt(args[0]); }
            catch (Exception ignored) {}
        }

        System.out.println("[R] Subindo na porta " + porta + " ...");

        try (ServerSocket server = new ServerSocket(porta))
        {
            while (true)
            {
                Socket conexao = server.accept();
                System.out.println("[R] Conexao de " + conexao.getInetAddress().getHostAddress());
                // Essa thread será responsável por conversar com esse cliente
                new Thread(() -> {
                    try (Socket s = conexao;
                         ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream());
                         ObjectInputStream  in  = new ObjectInputStream(s.getInputStream()))
                    {
                        while (true)
                        {
                            Object obj = in.readObject();

                            if (obj instanceof ComunicadoEncerramento)
                            {
                                System.out.println("[R] Encerramento recebido. Fechando conexao...");
                                break;
                            }
                            else if (obj instanceof Pedido)
                            {
                                Pedido p   = (Pedido) obj;
                                byte[] dados = p.getNumeros(); // usa o getter

                                byte[] ordenado = ordenarParallel(dados);
                                out.writeObject(new Resposta(ordenado));
                                out.flush();
                            }
                            else
                            {
                            }
                        }
                    }
                    catch (EOFException eof)
                    {
                    }
                    catch (Exception e)
                    {
                        System.err.println("[R] Erro na conexao: " + e);
                    }
                    finally
                    {
                        try { conexao.close(); } catch (IOException ignored) {}
                        System.out.println("[R] Conexao finalizada.");
                    }
                }, "R-Conexao").start();
            }
        }
        catch (IOException e)
        {
            System.err.println("[R] Falha no servidor: " + e);
        }
    }
}