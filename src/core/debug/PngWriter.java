package core.debug;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/**********************************************************************************************
 * Scrittore PNG minimale (RGBA 8 bit, nessun filtro) per gli screenshot di debug,
 * senza dipendenze da javafx.swing o java.desktop.
 */
public final class PngWriter {

    private PngWriter() {
    }

    /** Scrive l'immagine; pixel ARGB non premoltiplicati, riga per riga. */
    public static void write(Path mFile, int nWidth, int nHeight, int[] mArgb) throws IOException {
        ByteArrayOutputStream mRaw = new ByteArrayOutputStream();
        try (DeflaterOutputStream mZip = new DeflaterOutputStream(mRaw)) {
            byte[] mRow = new byte[1 + nWidth * 4];
            for (int y = 0; y < nHeight; y++) {
                mRow[0] = 0; // filtro "none"
                for (int x = 0; x < nWidth; x++) {
                    int c = mArgb[y * nWidth + x];
                    int i = 1 + x * 4;
                    mRow[i] = (byte) (c >> 16);
                    mRow[i + 1] = (byte) (c >> 8);
                    mRow[i + 2] = (byte) c;
                    mRow[i + 3] = (byte) (c >>> 24);
                }
                mZip.write(mRow);
            }
        }
        try (OutputStream mOut = Files.newOutputStream(mFile)) {
            mOut.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
            ByteArrayOutputStream mHeader = new ByteArrayOutputStream();
            DataOutputStream mData = new DataOutputStream(mHeader);
            mData.writeInt(nWidth);
            mData.writeInt(nHeight);
            mData.writeByte(8);  // bit per canale
            mData.writeByte(6);  // RGBA
            mData.writeByte(0);  // compressione
            mData.writeByte(0);  // filtro
            mData.writeByte(0);  // nessun interlacciamento
            chunk(mOut, "IHDR", mHeader.toByteArray());
            chunk(mOut, "IDAT", mRaw.toByteArray());
            chunk(mOut, "IEND", new byte[0]);
        }
    }

    private static void chunk(OutputStream mOut, String mType, byte[] mData) throws IOException {
        DataOutputStream mDataOut = new DataOutputStream(mOut);
        byte[] mTypeBytes = mType.getBytes(StandardCharsets.US_ASCII);
        mDataOut.writeInt(mData.length);
        mDataOut.write(mTypeBytes);
        mDataOut.write(mData);
        CRC32 mCrc = new CRC32();
        mCrc.update(mTypeBytes);
        mCrc.update(mData);
        mDataOut.writeInt((int) mCrc.getValue());
        mDataOut.flush();
    }
}
