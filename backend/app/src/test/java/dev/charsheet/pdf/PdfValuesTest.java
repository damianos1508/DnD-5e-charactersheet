package dev.charsheet.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PdfValuesTest {

    @Test
    void leavesOutTheBookOfARaceButKeepsTheMarkOfUnearthedArcana() {
        assertThat(PdfValues.withoutBook("Changeling (Mordenkainen Presents: Monsters of the Multiverse)"))
                .isEqualTo("Changeling");
        assertThat(PdfValues.withoutBook("Glitchling (UA)")).isEqualTo("Glitchling (UA)");
        assertThat(PdfValues.withoutBook("High Elf")).isEqualTo("High Elf");
    }
}
