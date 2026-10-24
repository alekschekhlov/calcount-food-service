package org.calcount.food.source;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BarcodesTest {

    @Test
    void anEan13WithALeadingZeroIsTheSameCodeAsTheUpc() {
        assertThat(Barcodes.normalize("0012345678905")).contains("012345678905");
        assertThat(Barcodes.normalize("012345678905")).contains("012345678905");
    }

    @Test
    void a14DigitGtinLosesItsPaddingZeros() {
        assertThat(Barcodes.normalize("00012345678905")).contains("012345678905");
        assertThat(Barcodes.normalize("04006381333931")).contains("4006381333931");
    }

    @Test
    void otherCodesKeepTheirLength() {
        assertThat(Barcodes.normalize("8410000000000")).contains("8410000000000");
        assertThat(Barcodes.normalize("96385074")).contains("96385074");
    }

    @Test
    void notABarcodeIsEmpty() {
        assertThat(Barcodes.normalize("1234567")).isEmpty();
        assertThat(Barcodes.normalize("123456789012345")).isEmpty();
        assertThat(Barcodes.normalize("84100000000a0")).isEmpty();
        assertThat(Barcodes.normalize(null)).isEmpty();
    }
}
