package cat.kardinebi;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import java.io.File;
import java.nio.ByteBuffer;

/**
 * Copies the video track of an mp4 into a new file and leaves the sound out.
 * Nothing is re-encoded: the samples go across as they are.
 */
final class VideoOnly {

    private VideoOnly() {}

    /** True when {@code out} holds a video with no audio track. */
    static boolean stripAudio(File in, File out) {
        MediaExtractor extractor = new MediaExtractor();
        MediaMuxer muxer = null;
        try {
            extractor.setDataSource(in.getAbsolutePath());
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("video/")) {
                    track = i;
                    format = f;
                    break;
                }
            }
            if (track < 0) return false;
            extractor.selectTrack(track);
            if (out.exists()) out.delete();
            muxer = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int dst = muxer.addTrack(format);
            muxer.start();
            ByteBuffer buffer = ByteBuffer.allocate(4 << 20);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            while (true) {
                int size = extractor.readSampleData(buffer, 0);
                if (size < 0) break;
                info.offset = 0;
                info.size = size;
                info.presentationTimeUs = extractor.getSampleTime();
                info.flags = (extractor.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                        ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                muxer.writeSampleData(dst, buffer, info);
                extractor.advance();
            }
            muxer.stop();
            return out.length() > 0;
        } catch (Throwable error) {
            return false;
        } finally {
            try { if (muxer != null) muxer.release(); } catch (Throwable ignored) { }
            extractor.release();
        }
    }
}
