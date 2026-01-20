package com.kv.service;

import com.kv.exception.LockException;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

@Service
public final class KeyValueStorage {

    private final ConcurrentHashMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();
    private final ReentrantReadWriteLock globalLock = new ReentrantReadWriteLock(true);

    private final BackendStorage backendStorage;

    public KeyValueStorage(BackendStorage backendStorage) {
        this.backendStorage = backendStorage;
    }

    private ReentrantLock getLockForKey(String key) {
        return locks.computeIfAbsent(key, k -> new ReentrantLock(true));
    }

    public String get(String key) throws InterruptedException {
        if (!globalLock.readLock().tryLock(100, TimeUnit.MILLISECONDS)) {
            throw new LockException();
        }

        try {
            var lock = this.getLockForKey(key);
            if (!lock.tryLock(100, TimeUnit.MILLISECONDS)) {
                throw new LockException();
            }

            try {
                return this.backendStorage.getValue(key);
            } finally {
                lock.unlock();
            }

        } finally {
            globalLock.readLock().unlock();
        }
    }

    public String putKey(String key, String value, long version) throws InterruptedException {
        if (!globalLock.readLock().tryLock(100, TimeUnit.MILLISECONDS)) {
            throw new LockException();
        }

        try {
            var lock = this.getLockForKey(key);
            if (!lock.tryLock(100, TimeUnit.MILLISECONDS)) {
                throw new LockException();
            }

            try {
                return this.backendStorage.setValue(key, value, version);
            } finally {
                lock.unlock();
            }

        } finally {
            globalLock.readLock().unlock();
        }
    }

    public String patchKey(String key, String delta, long version) throws InterruptedException {
        if (!globalLock.readLock().tryLock(100, TimeUnit.MILLISECONDS)) {
            throw new LockException();
        }

        try {
            var lock = this.getLockForKey(key);
            if (!lock.tryLock(100, TimeUnit.MILLISECONDS)) {
                throw new LockException();
            }

            try {
                return this.backendStorage.patchValue(key, delta, version);
            } finally {
                lock.unlock();
            }

        } finally {
            globalLock.readLock().unlock();
        }
    }

    public Set<String> getAllKeys() throws InterruptedException {
        if (!globalLock.writeLock().tryLock(5, TimeUnit.SECONDS)) {
            throw new LockException();
        }

        try {
            return backendStorage.getAllKeysSnapshot();
        } finally {
            globalLock.writeLock().unlock();
        }
    }
}
