package com.training.day23;

import java.util.concurrent.locks.LockSupport;

/**
 * Day 23 - Q1~Q5: SyncLab —— synchronized 深挖：锁的到底是<strong>什么</strong>
 * <p>
 * ═══════════════════════════════════════════════════════════
 * ★ 必读：今天整节读一遍（考点全在里面）
 * ═══════════════════════════════════════════════════════════
 * <p>
 * ═══════════════════════════════════════════════════════════
 * 一、★ 一句话：synchronized 锁的是**对象**，不是代码
 * ═══════════════════════════════════════════════════════════
 * <pre>
 *   synchronized (obj) { ... }        → 锁住 obj 这个对象的 monitor
 *   public synchronized void m()      → 锁住 this（实例方法）
 *   public static synchronized void m() → 锁住 SyncLab.class（Class 对象）
 * </pre>
 * 所以"两个方法都加了 synchronized"**不等于**它们互斥 ——
 * 只有**锁的是同一个对象**才互斥。这是今天四道实验的核心。
 * <p>
 * ═══════════════════════════════════════════════════════════
 * 二、★★ 方法级 vs 代码块：字节码里根本不是一回事
 * ═══════════════════════════════════════════════════════════
 * <pre>
 *   同步代码块 → 字节码里有 monitorenter / monitorexit（成对，异常路径再多一个）
 *   同步方法   → 字节码里【没有】monitorenter！靠方法访问标志 ACC_SYNCHRONIZED
 * </pre>
 * 也就是说：JVM 对这两种写法是**两条不同的实现路径**。
 * 收尾题会让你用 {@code javap -c -v} 把这两样东西都贴出来。
 * <p>
 * ═══════════════════════════════════════════════════════════
 * 三、★ 对象头的 Mark Word（面试必问，但别背 JDK 8 的表）
 * ═══════════════════════════════════════════════════════════
 * 每个对象开头都有一段头部数据，64 位 JVM 上是：
 * <pre>
 *   对象头 = Mark Word（8 字节） + Klass Pointer（4 或 8 字节）
 *   Mark Word 里装着：hashCode、GC 分代年龄、**锁标志位 / 锁状态**
 * </pre>
 * JDK 8 那张"无锁 → 偏向锁 → 轻量级锁 → 重量级锁"的升级表，在 **JDK 21 已经过时**：
 * <pre>
 *   JDK 15 起偏向锁被标记废弃，JDK 18 起【彻底删除】—— 所以 JDK 21 里
 *   -XX:+UseBiasedLocking 这个参数已经不存在了
 *   现在的路径是：无锁 → 轻量级锁（自旋/CAS） → 重量级锁（真阻塞）
 * </pre>
 * ⚠️ 面试时你要是把"偏向锁"当现行机制讲，会被认为只背过老文章。
 * <p>
 * ═══════════════════════════════════════════════════════════
 * 四、★ 可重入：同一个线程可以重复拿同一把锁
 * ═══════════════════════════════════════════════════════════
 * 锁里记着"是哪个线程拿的 + 拿了几次"。同一个线程再进来，计数 +1，直接放行，
 * 出去了再 -1，减到 0 才真正释放。所以 synchronized 方法里调自己的另一个
 * synchronized 方法**不会死锁**。Q5 就是验证这个。
 * <p>
 * ═══════════════════════════════════════════════════════════
 * 五、今天的 TODO
 * ═══════════════════════════════════════════════════════════
 * <pre>
 *   TODO Q1: sameInstanceMillis      2 线程 + 同一实例 → 应该【互斥】(约 600ms)
 *   TODO Q2: differentInstancesMillis 2 线程 + 各自 new 一个实例 → 应该【不互斥】(约 300ms)
 *   TODO Q3: staticMillis            2 线程 + static 方法 → 应该【互斥】(约 600ms)
 *   TODO Q4: mixedLocksMillis        同一实例，一个锁 this、一个锁 lock 字段 → 【不互斥】(约 300ms)
 *   TODO Q5: reentrantDepth          同一线程递归进同一个锁 → 不死锁
 * </pre>
 * <p>
 * 四个 millis 方法都是**同一套骨架**（你 Day 22 练过）：
 * 记开始时间 → 起线程 → 跑任务 → 全部 join → 返回毫秒数。
 * <p>
 * 规矩：**只改 TODO 里抛异常那一行**，签名、字段、类注释都不许动。
 */
public class SyncLab {

    /** 每个任务固定耗时 300ms。用 LockSupport 而不是 Thread.sleep —— 它不抛受检异常。 */
    private static final long TASK_NANOS = 300_000_000L;

    /** 给 Q4 用的独立锁对象。 */
    private final Object lock = new Object();

    // ═══════════════════════════════════════════════════════════
    // 被测任务（这四个不用改，它们是实验的"标尺"）
    // ═══════════════════════════════════════════════════════════

    /** 同步**实例方法**：锁住 {@code this}。 */
    public synchronized void taskOnThis() {
        LockSupport.parkNanos(TASK_NANOS);
    }

    /** 同步**代码块**，锁的是字段 {@code lock}，不是 this。 */
    public void taskOnLockField() {
        synchronized (lock) {
            LockSupport.parkNanos(TASK_NANOS);
        }
    }

    /** **static** 同步方法：锁住 {@code SyncLab.class} 这个 Class 对象。 */
    public static synchronized void taskStatic() {
        LockSupport.parkNanos(TASK_NANOS);
    }

    /** 给收尾题 javap 用：一个空的同步代码块。 */
    public void blockLevel() {
        synchronized (this) {
            // 故意留空 —— 只为让字节码里出现 monitorenter / monitorexit
        }
    }

    // ═══════════════════════════════════════════════════════════
    // TODO Q1
    // ═══════════════════════════════════════════════════════════
    /**
     * 起 **2 条**线程，**都调同一个对象的 {@link #taskOnThis()}**，全部 join，
     * 返回从"开始起线程"到"两条都结束"的毫秒数。
     * <p>
     * 契约：
     * <ul>
     *   <li>返回值 **&gt;= 550** —— 因为两个线程抢同一个对象的锁，只能一个跑完另一个再跑，约 600ms</li>
     * </ul>
     * <p>
     * 提醒：要真的 2 条线程，不要串行调两次方法。
     */
    public long sameInstanceMillis() throws InterruptedException {
        throw new UnsupportedOperationException("TODO Q1");
    }

    // ═══════════════════════════════════════════════════════════
    // TODO Q2
    // ═══════════════════════════════════════════════════════════
    /**
     * 起 **2 条**线程，**各自 {@code new SyncLab()}** 一个实例，各自调自己实例的
     * {@link #taskOnThis()}，全部 join，返回毫秒数。
     * <p>
     * 契约：
     * <ul>
     *   <li>返回值 **&lt; 450** —— 因为锁的是各自的 this，是**两把不同的锁**，可以同时跑，约 300ms</li>
     * </ul>
     * <p>
     * ⚠️ 这一题是今天的核心实验：**两个方法都写了 {@code synchronized}，却完全不互斥。**
     */
    public long differentInstancesMillis() throws InterruptedException {
        throw new UnsupportedOperationException("TODO Q2");
    }

    // ═══════════════════════════════════════════════════════════
    // TODO Q3
    // ═══════════════════════════════════════════════════════════
    /**
     * 起 **2 条**线程，都调 {@code SyncLab.taskStatic()}（static 方法），全部 join，返回毫秒数。
     * <p>
     * 契约：
     * <ul>
     *   <li>返回值 **&gt;= 550** —— static 方法锁的是 {@code SyncLab.class}，
     *       整个 JVM 只有这一个 Class 对象，所以**哪怕是不同实例也互斥**</li>
     * </ul>
     * <p>
     * 对照 Q2 想：为什么 Q2 不互斥、Q3 互斥？
     */
    public static long staticMillis() throws InterruptedException {
        throw new UnsupportedOperationException("TODO Q3");
    }

    // ═══════════════════════════════════════════════════════════
    // TODO Q4
    // ═══════════════════════════════════════════════════════════
    /**
     * 起 **2 条**线程，**都拿当前这个实例**：
     * <ul>
     *   <li>线程 A 调 {@link #taskOnThis()}（锁 {@code this}）</li>
     *   <li>线程 B 调 {@link #taskOnLockField()}（锁字段 {@code lock}）</li>
     * </ul>
     * 全部 join，返回毫秒数。
     * <p>
     * 契约：
     * <ul>
     *   <li>返回值 **&lt; 450** —— 两把**不同的锁**，互不阻塞，约 300ms</li>
     * </ul>
     * <p>
     * ⚠️ 同一个对象上的两段 synchronized 代码，也可能**完全不互斥**。
     */
    public long mixedLocksMillis() throws InterruptedException {
        throw new UnsupportedOperationException("TODO Q4");
    }

    // ═══════════════════════════════════════════════════════════
    // TODO Q5
    // ═══════════════════════════════════════════════════════════
    /**
     * 验证**可重入**：用 {@code synchronized (this)} 保护递归调用，返回递归深度。
     * <p>
     * 契约：
     * <ul>
     *   <li>{@code reentrantDepth(5)} == 5</li>
     *   <li>{@code reentrantDepth(0)} == 0</li>
     *   <li>递归基准：{@code n <= 0} 时返回 {@code 0}；否则返回 {@code 1 + reentrantDepth(n - 1)}</li>
     *   <li>⚠️ 必须让**每一次递归**都在 {@code synchronized} 里。如果锁不可重入，这题会永久卡死</li>
     * </ul>
     * <p>
     * 收尾题会问：为什么它不会卡死？锁里记着什么？
     */
    public int reentrantDepth(int n) {
        throw new UnsupportedOperationException("TODO Q5");
    }
}
