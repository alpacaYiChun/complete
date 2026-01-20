package com.kv.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KeyValueStorageTest {

    @Mock
    private BackendStorage backendStorage;

    @InjectMocks
    private KeyValueStorage keyValueStorage;

    @Test
    void get_shouldReturnValue_whenLockAcquired() throws Exception {
        when(backendStorage.getValue("k1")).thenReturn("v1");

        String result = keyValueStorage.get("k1");

        assertEquals("v1", result);
        verify(backendStorage).getValue("k1");
        verifyNoMoreInteractions(backendStorage);
    }

    @Test
    void putKey_shouldReturnValue_whenLockAcquired() throws Exception {
        when(backendStorage.setValue("k1", "v1", 123L)).thenReturn("OK");

        String result = keyValueStorage.putKey("k1", "v1", 123L);

        assertEquals("OK", result);
        verify(backendStorage).setValue("k1", "v1", 123L);
        verifyNoMoreInteractions(backendStorage);
    }

    @Test
    void patchKey_shouldReturnValue_whenLockAcquired() throws Exception {
        when(backendStorage.patchValue("k1", "delta", 999L)).thenReturn("PATCHED");

        String result = keyValueStorage.patchKey("k1", "delta", 999L);

        assertEquals("PATCHED", result);
        verify(backendStorage).patchValue("k1", "delta", 999L);
        verifyNoMoreInteractions(backendStorage);
    }
}
