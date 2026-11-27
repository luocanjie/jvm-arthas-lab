package com.example.lab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

@SpringBootApplication
@RestController
public class LabApplication {
    private final Map<Long, byte[]> cache = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();
    private final ExecutorService pool = new ThreadPoolExecutor(2, 2, 0L,
            TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(10), new ThreadPoolExecutor.AbortPolicy());
    private volatile boolean cpuRunning = false;

    public static void main(String[] args) { SpringApplication.run(LabApplication.class, args); }

    @GetMapping("/lab/cpu/start")
    public String startCpu() {
        if (cpuRunning) return "already running";
        cpuRunning = true;
        Thread t = new Thread(() -> {
            long x = 0;
            while (cpuRunning) { x = x * 1664525 + 1013904223; if ((x & 1023) == 7) Thread.onSpinWait(); }
        }, "lab-cpu-hot-thread");
        t.setDaemon(true); t.start();
        return "cpu worker started";
    }
    @GetMapping("/lab/cpu/stop")
    public String stopCpu() { cpuRunning = false; return "stop requested"; }

    @GetMapping("/lab/young-gc")
    public String youngGc(@RequestParam(defaultValue="3000") int batches) {
        if (batches < 1 || batches > 20000) return "batches must be 1..20000";
        long checksum = 0;
        for (int i=0; i<batches; i++) {
            byte[] temp = new byte[64 * 1024];
            temp[0] = (byte)i;
            checksum += temp[0];
            if ((i & 127) == 0) Thread.yield();
        }
        return "allocated approximately " + (batches * 64L / 1024) + " MB transiently, checksum=" + checksum;
    }

    @GetMapping("/lab/old-gen")
    public String oldGen(@RequestParam(defaultValue="8") int mb) {
        if (mb < 1 || mb > 32) return "mb must be 1..32";
        for (int i=0;i<mb;i++) cache.put(ids.incrementAndGet(), new byte[1024 * 1024]);
        return "retained entries=" + cache.size();
    }
    @GetMapping("/lab/cache/clear")
    public String clear() { cache.clear(); return "cache cleared"; }
    @GetMapping("/lab/cache/size")
    public int cacheSize() { return cache.size(); }

    @GetMapping("/lab/pool")
    public String pool(@RequestParam(defaultValue="5") int count) {
        if (count < 1 || count > 30) return "count must be 1..30";
        int accepted=0, rejected=0;
        for(int i=0;i<count;i++) {
            try { pool.execute(() -> { try { Thread.sleep(15000); } catch(InterruptedException e) { Thread.currentThread().interrupt(); } }); accepted++; }
            catch (RejectedExecutionException ex) { rejected++; }
        }
        ThreadPoolExecutor p=(ThreadPoolExecutor)pool;
        return "accepted="+accepted+", rejected="+rejected+", active="+p.getActiveCount()+", queued="+p.getQueue().size();
    }

    @GetMapping("/lab/slow")
    public String slow() throws InterruptedException { return slowBusiness(); }
    public String slowBusiness() throws InterruptedException { queryRemote(); return "ok"; }
    public void queryRemote() throws InterruptedException { Thread.sleep(1200); }
}
