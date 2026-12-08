package com.mywallet;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Unit test khởi tạo cơ bản cho module Android app.
 */
public class ExampleUnitTest {

    @Test
    public void packageStructureCheck() {
        assertEquals("com.mywallet", BuildConfig.APPLICATION_ID);
    }
}

