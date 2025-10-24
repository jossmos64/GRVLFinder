package vector_tile;

import com.google.protobuf.InvalidProtocolBufferException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * FIXED: Properly handles GZIP compression and protobuf parsing
 * Mapbox Vector Tiles are GZIP-compressed protobuf
 */
public class VectorTile {

    public static class Tile {
        private List<Layer> layers = new ArrayList<>();

        public static Tile parseFrom(byte[] data) throws InvalidProtocolBufferException {
            try {
                // Check if data is GZIP compressed (starts with 0x1f 0x8b)
                if (data.length >= 2 && data[0] == (byte) 0x1f && data[1] == (byte) 0x8b) {
                    // Decompress GZIP
                    ByteArrayInputStream bais = new ByteArrayInputStream(data);
                    GZIPInputStream gzis = new GZIPInputStream(bais);
                    byte[] decompressed = readAllBytes(gzis);
                    gzis.close();
                    return parseProtobuf(decompressed);
                } else {
                    // Already uncompressed
                    return parseProtobuf(data);
                }
            } catch (IOException e) {
                throw new InvalidProtocolBufferException("Failed to parse tile: " + e.getMessage());
            }
        }

        private static byte[] readAllBytes(GZIPInputStream gzis) throws IOException {
            byte[] buffer = new byte[4096];
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            int bytesRead;
            while ((bytesRead = gzis.read(buffer)) != -1) {
                baos.write(buffer, 0, bytesRead);
            }
            return baos.toByteArray();
        }

        private static Tile parseProtobuf(byte[] data) throws IOException {
            Tile tile = new Tile();
            int pos = 0;

            while (pos < data.length) {
                if (pos + 1 >= data.length) break;

                int tag = data[pos++] & 0xFF;
                int fieldNumber = tag >> 3;
                int wireType = tag & 0x07;

                if (fieldNumber == 3 && wireType == 2) { // Layer field
                    int length = readVarint32(data, pos);
                    pos += getVarint32Size(length);

                    if (pos + length > data.length) {
                        break; // Corrupted data
                    }

                    byte[] layerData = new byte[length];
                    System.arraycopy(data, pos, layerData, 0, length);
                    pos += length;

                    try {
                        tile.layers.add(Layer.parseFrom(layerData));
                    } catch (Exception e) {
                        // Skip corrupted layer
                    }
                } else {
                    pos = skipField(data, pos, wireType);
                }
            }

            return tile;
        }

        public List<Layer> getLayersList() {
            return layers;
        }

        private static int readVarint32(byte[] data, int pos) {
            if (pos >= data.length) return 0;

            int result = 0;
            int shift = 0;

            for (int i = 0; i < 5 && pos < data.length; i++) {
                byte b = data[pos++];
                result |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return result;
                }
                shift += 7;
            }

            return result;
        }

        private static int getVarint32Size(int value) {
            if (value < 0) return 5;
            if (value < (1 << 7)) return 1;
            if (value < (1 << 14)) return 2;
            if (value < (1 << 21)) return 3;
            if (value < (1 << 28)) return 4;
            return 5;
        }

        private static int skipField(byte[] data, int pos, int wireType) {
            switch (wireType) {
                case 0: // Varint
                    while (pos < data.length && (data[pos] & 0x80) != 0) pos++;
                    return pos < data.length ? pos + 1 : data.length;

                case 2: // Length-delimited
                    int length = readVarint32(data, pos);
                    pos += getVarint32Size(length);
                    return Math.min(pos + length, data.length);

                default:
                    return pos;
            }
        }

        public static class Layer {
            private String name = "";
            private int extent = 4096;
            private List<Feature> features = new ArrayList<>();

            public static Layer parseFrom(byte[] data) throws IOException {
                Layer layer = new Layer();
                int pos = 0;

                while (pos < data.length) {
                    if (pos + 1 >= data.length) break;

                    int tag = data[pos++] & 0xFF;
                    int fieldNumber = tag >> 3;
                    int wireType = tag & 0x07;

                    if (fieldNumber == 1 && wireType == 2) { // name
                        int length = readVarint32(data, pos);
                        pos += getVarint32Size(length);
                        if (pos + length <= data.length) {
                            layer.name = new String(data, pos, length, "UTF-8");
                            pos += length;
                        }
                    } else if (fieldNumber == 2 && wireType == 2) { // features
                        int length = readVarint32(data, pos);
                        pos += getVarint32Size(length);
                        if (pos + length <= data.length) {
                            byte[] featureData = new byte[length];
                            System.arraycopy(data, pos, featureData, 0, length);
                            pos += length;
                            try {
                                layer.features.add(Feature.parseFrom(featureData));
                            } catch (Exception e) {
                                // Skip corrupted feature
                            }
                        }
                    } else if (fieldNumber == 5 && wireType == 0) { // extent
                        layer.extent = readVarint32(data, pos);
                        pos += getVarint32Size(layer.extent);
                    } else {
                        pos = skipField(data, pos, wireType);
                    }
                }

                return layer;
            }

            public String getName() {
                return name;
            }

            public int getExtent() {
                return extent;
            }

            public List<Feature> getFeaturesList() {
                return features;
            }
        }

        public static class Feature {
            private List<Integer> geometry = new ArrayList<>();

            public static Feature parseFrom(byte[] data) throws IOException {
                Feature feature = new Feature();
                int pos = 0;

                while (pos < data.length) {
                    if (pos + 1 >= data.length) break;

                    int tag = data[pos++] & 0xFF;
                    int fieldNumber = tag >> 3;
                    int wireType = tag & 0x07;

                    if (fieldNumber == 4 && wireType == 2) { // geometry
                        int length = readVarint32(data, pos);
                        pos += getVarint32Size(length);

                        int endPos = Math.min(pos + length, data.length);
                        while (pos < endPos) {
                            int value = readVarint32(data, pos);
                            feature.geometry.add(value);
                            pos += getVarint32Size(value);
                        }
                    } else {
                        pos = skipField(data, pos, wireType);
                    }
                }

                return feature;
            }

            public List<Integer> getGeometryList() {
                return geometry;
            }
        }
    }

    // Helper class for output stream
    private static class ByteArrayOutputStream extends java.io.ByteArrayOutputStream {
        public ByteArrayOutputStream() {
            super(8192);
        }
    }
}