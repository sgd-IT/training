package com.training.day23;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Day 23 测试 —— 契约都在断言消息里，先读再动手。
 * <p>
 * **5 个随 TODO 变绿**（Q1~Q5）；最后 3 个是**天然绿**（不写实现，先跑一遍看它们在说什么）。
 * <p>
 * ⚠️ Q1~Q4 是**计时**测试：400ms / 600ms 这种量级的差，不是毫秒级抖动，
 * 所以判定线放在 450 / 550，两边各留 150ms 余量。
 * <p>
 * ⚠️ **绿了不代表你真懂了** —— 今天真正的问题在收尾题：
 * 你能不能用 {@code javap} 把 {@code monitorenter} 和 {@code ACC_SYNCHRONIZED} 贴出来。
 */
class SyncLabTest {

    // ═══════════════════════════════════════════════════════════
    // Q1 · 同一个实例 = 同一把锁 = 互斥
    // ═══════════════════════════════════════════════════════════

    @Test
    void q1_sameInstanceBlocksEachOther() throws InterruptedException {
        long ms = new SyncLab().sameInstanceMillis();
        System.out.println("[Q1] 同一实例两条线程耗时 " + ms + " ms");
        assertTrue(ms >= 550,
                "期望 >= 550ms（两个线程抢同一个 this 的锁，只能排队），实际 = " + ms
                        + " —— 太短说明你根本没起 2 条线程，或者只调了一次任务");
    }

    // ═══════════════════════════════════════════════════════════
    // Q2 · 不同实例 = 不同锁 = 不互斥（今天第一个反直觉）
    // ═══════════════════════════════════════════════════════════

    @Test
    void q2_differentInstancesRunInParallel() throws InterruptedException {
        long ms = new SyncLab().differentInstancesMillis();
        System.out.println("[Q2] 两个实例各一条线程耗时 " + ms + " ms");
        assertTrue(ms < 450,
                "期望 < 450ms（各自锁自己的 this，两把锁互不相干，应该并行），实际 = " + ms
                        + " —— 太长说明两条线程用的是同一个实例");
    }

    // ═══════════════════════════════════════════════════════════
    // Q3 · static 锁的是 Class 对象 = 跨实例也互斥
    // ═══════════════════════════════════════════════════════════

    @Test
    void q3_staticLocksTheClassObject() throws InterruptedException {
        long ms = SyncLab.staticMillis();
        System.out.println("[Q3] static 方法两条线程耗时 " + ms + " ms");
        assertTrue(ms >= 550,
                "期望 >= 550ms（static 方法锁的是 SyncLab.class，全 JVM 只有这一个），实际 = " + ms
                        + " —— 太短说明你没调 static 方法，或者调成了实例方法");
    }

    // ═══════════════════════════════════════════════════════════
    // Q4 · 同一个对象，两把不同的锁 = 照样不互斥
    // ═══════════════════════════════════════════════════════════

    @Test
    void q4_sameObjectDifferentLocksDoNotBlock() throws InterruptedException {
        long ms = new SyncLab().mixedLocksMillis();
        System.out.println("[Q4] 同实例两把不同锁耗时 " + ms + " ms");
        assertTrue(ms < 450,
                "期望 < 450ms（一个锁 this、一个锁 lock 字段，是两把锁），实际 = " + ms
                        + " —— 太长说明两条线程锁的是同一个对象");
    }

    // ═══════════════════════════════════════════════════════════
    // Q5 · 可重入：同一线程可以重复进同一把锁
    // ═══════════════════════════════════════════════════════════

    @Test
    void q5_reentrantDoesNotDeadlock() {
        SyncLab lab = new SyncLab();
        assertEquals(5, lab.reentrantDepth(5),
                "递归 5 层，每层都在 synchronized 里；不可重入的锁会在这里永久卡死");
        assertEquals(0, lab.reentrantDepth(0), "n <= 0 时返回 0");
    }

    // ═══════════════════════════════════════════════════════════
    // 天然绿 1~3 · 不写实现，先跑一遍看断言在说什么
    // ═══════════════════════════════════════════════════════════

    @Test
    void concept1_holdsLockTellsYouWhichObjectIsHeld() {
        Object o = new Object();
        assertFalse(Thread.holdsLock(o), "块外：没持有");
        synchronized (o) {
            assertTrue(Thread.holdsLock(o),
                    "Thread.holdsLock(obj) 能直接告诉你「当前线程是否持有这个对象的锁」——"
                            + " 这是排查「我到底锁了谁」的第一工具");
        }
        assertFalse(Thread.holdsLock(o), "出了块：已释放");
    }

    @Test
    void concept2_methodLevelVsBlockLevelInTheClassFile() throws Exception {
        int methodLevel = SyncLab.class.getMethod("taskOnThis").getModifiers();
        int blockLevel = SyncLab.class.getMethod("taskOnLockField").getModifiers();

        assertTrue(Modifier.isSynchronized(methodLevel),
                "同步【方法】：方法访问标志里有 ACC_SYNCHRONIZED，字节码里并没有 monitorenter");
        assertFalse(Modifier.isSynchronized(blockLevel),
                "同步【代码块】：方法标志里没有 SYNCHRONIZED，靠的是字节码里的 monitorenter / monitorexit");
    }

    @Test
    void concept3_waitNeedsTheMonitor() {
        Object o = new Object();
        assertThrows(IllegalMonitorStateException.class, o::wait,
                "没先 synchronized (o) 就调 o.wait() → IllegalMonitorStateException："
                        + "wait 必须在持有该对象 monitor 时才能调");
    }
}
