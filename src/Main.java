import java.util.Random;
import java.util.Scanner;

class ArrClass {
    private final int dim;
    private final int threadNum;
    public final int[] arr;

    public ArrClass(int dim, int threadNum) {
        this.dim = dim;
        this.threadNum = threadNum;
        arr = new int[dim];

        Random random = new Random();
        for (int i = 0; i < dim; i++) {
            arr[i] = random.nextInt(100000) + 1;
        }

        // Вставляємо один негативний елемент
        int negativeIndex = random.nextInt(dim);
        int negativeValue = -(random.nextInt(900) + 100);
        arr[negativeIndex] = negativeValue;
        System.out.println("Inserted negative element: arr[" + negativeIndex + "] = " + negativeValue);
    }

    // Пошук мінімуму в частині масиву [startIndex, finishIndex)
    public int partMin(int startIndex, int finishIndex) {
        int localMin = arr[startIndex];
        for (int i = startIndex + 1; i < finishIndex; i++) {
            if (arr[i] < localMin) {
                localMin = arr[i];
            }
        }
        return localMin;
    }

    // Пошук індексу мінімуму в частині масиву [startIndex, finishIndex)
    public int partMinIndex(int startIndex, int finishIndex) {
        int localMin = arr[startIndex];
        int localMinIndex = startIndex;
        for (int i = startIndex + 1; i < finishIndex; i++) {
            if (arr[i] < localMin) {
                localMin = arr[i];
                localMinIndex = i;
            }
        }
        return localMinIndex;
    }

    private int globalMin = Integer.MAX_VALUE;
    private int globalMinIndex = -1;

    // Синхронізований збір результатів від потоків
    synchronized public void collectMin(int value, int index) {
        if (value < globalMin || (value == globalMin && (globalMinIndex == -1 || index < globalMinIndex))) {
            globalMin = value;
            globalMinIndex = index;
        }
    }

    private int threadCount = 0;

    synchronized public void incThreadCount() {
        threadCount++;
        notify();
    }

    private int getThreadCount() {
        return threadCount;
    }

    // Очікуємо завершення всіх потоків через wait/notify
    synchronized public int getGlobalMin() {
        while (getThreadCount() < threadNum) {
            try {
                wait();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        return globalMin;
    }

    synchronized public int getGlobalMinIndex() {
        return globalMinIndex;
    }

    // Запуск паралельного пошуку мінімуму
    public int threadMin() {
        ThreadMin[] threads = new ThreadMin[threadNum];

        int baseSize = dim / threadNum;
        int remainder = dim % threadNum;
        int start = 0;

        for (int i = 0; i < threadNum; i++) {
            int partSize = baseSize + (i < remainder ? 1 : 0);
            int end = start + partSize;
            threads[i] = new ThreadMin("Thread-" + (i + 1), start, end, this);
            start = end;
        }

        for (ThreadMin t : threads) {
            t.start();
        }

        return getGlobalMin();
    }
}

class ThreadMin extends Thread {
    private final int startIndex;
    private final int finishIndex;
    private final ArrClass arrClass;

    public ThreadMin(String name, int startIndex, int finishIndex, ArrClass arrClass) {
        super(name);
        this.startIndex = startIndex;
        this.finishIndex = finishIndex;
        this.arrClass = arrClass;
    }

    @Override
    public void run() {
        int localMinIndex = arrClass.partMinIndex(startIndex, finishIndex);
        int localMin = arrClass.arr[localMinIndex];

        System.out.printf("%s -> [%d..%d], local min = %d, index = %d%n",
                getName(), startIndex, finishIndex - 1, localMin, localMinIndex);

        arrClass.collectMin(localMin, localMinIndex);
        arrClass.incThreadCount();
    }
}

public class Main {

    public static void main(String[] args) {
        final int arraySize = 1_000_000;

        int threadCount;
        if (args.length > 0) {
            threadCount = Integer.parseInt(args[0]);
        } else {
            Scanner scanner = new Scanner(System.in);
            System.out.print("Enter number of threads: ");
            threadCount = scanner.nextInt();
        }
        if (threadCount < 1) threadCount = 1;
        if (threadCount > arraySize) threadCount = arraySize;

        ArrClass arrClass = new ArrClass(arraySize, threadCount);

        // Послідовний пошук для перевірки
        long seqStart = System.currentTimeMillis();
        int seqMinIndex = arrClass.partMinIndex(0, arraySize);
        int seqMin = arrClass.arr[seqMinIndex];
        long seqEnd = System.currentTimeMillis();
        System.out.println("\n--- Sequential ---");
        System.out.println("Min = " + seqMin + ", index = " + seqMinIndex);
        System.out.println("Time = " + (seqEnd - seqStart) + " ms");

        // Паралельний пошук
        long parStart = System.currentTimeMillis();
        int parMin = arrClass.threadMin();
        int parMinIndex = arrClass.getGlobalMinIndex();
        long parEnd = System.currentTimeMillis();
        System.out.println("\n--- Parallel (" + threadCount + " threads) ---");
        System.out.println("Min = " + parMin + ", index = " + parMinIndex);
        System.out.println("Time = " + (parEnd - parStart) + " ms");
    }
}