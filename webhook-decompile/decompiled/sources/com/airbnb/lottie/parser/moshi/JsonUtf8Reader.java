package com.airbnb.lottie.parser.moshi;

import androidx.annotation.Nullable;
import com.airbnb.lottie.parser.moshi.JsonReader;
import java.io.EOFException;
import java.io.IOException;
import okio.Buffer;
import okio.BufferedSource;
import okio.ByteString;
import org.apache.http.message.BasicHeaderValueFormatter;

/* loaded from: classes56.dex */
final class JsonUtf8Reader extends JsonReader {
    private static final long MIN_INCOMPLETE_INTEGER = -922337203685477580L;
    private static final int NUMBER_CHAR_DECIMAL = 3;
    private static final int NUMBER_CHAR_DIGIT = 2;
    private static final int NUMBER_CHAR_EXP_DIGIT = 7;
    private static final int NUMBER_CHAR_EXP_E = 5;
    private static final int NUMBER_CHAR_EXP_SIGN = 6;
    private static final int NUMBER_CHAR_FRACTION_DIGIT = 4;
    private static final int NUMBER_CHAR_NONE = 0;
    private static final int NUMBER_CHAR_SIGN = 1;
    private static final int PEEKED_BEGIN_ARRAY = 3;
    private static final int PEEKED_BEGIN_OBJECT = 1;
    private static final int PEEKED_BUFFERED = 11;
    private static final int PEEKED_BUFFERED_NAME = 15;
    private static final int PEEKED_DOUBLE_QUOTED = 9;
    private static final int PEEKED_DOUBLE_QUOTED_NAME = 13;
    private static final int PEEKED_END_ARRAY = 4;
    private static final int PEEKED_END_OBJECT = 2;
    private static final int PEEKED_EOF = 18;
    private static final int PEEKED_FALSE = 6;
    private static final int PEEKED_LONG = 16;
    private static final int PEEKED_NONE = 0;
    private static final int PEEKED_NULL = 7;
    private static final int PEEKED_NUMBER = 17;
    private static final int PEEKED_SINGLE_QUOTED = 8;
    private static final int PEEKED_SINGLE_QUOTED_NAME = 12;
    private static final int PEEKED_TRUE = 5;
    private static final int PEEKED_UNQUOTED = 10;
    private static final int PEEKED_UNQUOTED_NAME = 14;
    private final Buffer buffer;
    private int peeked = 0;
    private long peekedLong;
    private int peekedNumberLength;

    @Nullable
    private String peekedString;
    private final BufferedSource source;
    private static final ByteString SINGLE_QUOTE_OR_SLASH = ByteString.encodeUtf8("'\\");
    private static final ByteString DOUBLE_QUOTE_OR_SLASH = ByteString.encodeUtf8(BasicHeaderValueFormatter.UNSAFE_CHARS);
    private static final ByteString UNQUOTED_STRING_TERMINALS = ByteString.encodeUtf8("{}[]:, \n\t\r\f/\\;#=");
    private static final ByteString LINEFEED_OR_CARRIAGE_RETURN = ByteString.encodeUtf8("\n\r");
    private static final ByteString CLOSING_BLOCK_COMMENT = ByteString.encodeUtf8("*/");

    JsonUtf8Reader(BufferedSource source) {
        if (source == null) {
            throw new NullPointerException("source == null");
        }
        this.source = source;
        this.buffer = source.buffer();
        pushScope(6);
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public void beginArray() throws IOException {
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 3) {
            pushScope(1);
            this.pathIndices[this.stackSize - 1] = 0;
            this.peeked = 0;
            return;
        }
        throw new JsonDataException("Expected BEGIN_ARRAY but was " + peek() + " at path " + getPath());
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public void endArray() throws IOException {
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 4) {
            this.stackSize--;
            int[] iArr = this.pathIndices;
            int i = this.stackSize - 1;
            iArr[i] = iArr[i] + 1;
            this.peeked = 0;
            return;
        }
        throw new JsonDataException("Expected END_ARRAY but was " + peek() + " at path " + getPath());
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public void beginObject() throws IOException {
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 1) {
            pushScope(3);
            this.peeked = 0;
            return;
        }
        throw new JsonDataException("Expected BEGIN_OBJECT but was " + peek() + " at path " + getPath());
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public void endObject() throws IOException {
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 2) {
            this.stackSize--;
            this.pathNames[this.stackSize] = null;
            int[] iArr = this.pathIndices;
            int i = this.stackSize - 1;
            iArr[i] = iArr[i] + 1;
            this.peeked = 0;
            return;
        }
        throw new JsonDataException("Expected END_OBJECT but was " + peek() + " at path " + getPath());
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public boolean hasNext() throws IOException {
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        return (p == 2 || p == 4 || p == 18) ? false : true;
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public JsonReader.Token peek() throws IOException {
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        switch (p) {
            case 1:
                return JsonReader.Token.BEGIN_OBJECT;
            case 2:
                return JsonReader.Token.END_OBJECT;
            case 3:
                return JsonReader.Token.BEGIN_ARRAY;
            case 4:
                return JsonReader.Token.END_ARRAY;
            case 5:
            case 6:
                return JsonReader.Token.BOOLEAN;
            case 7:
                return JsonReader.Token.NULL;
            case 8:
            case 9:
            case 10:
            case 11:
                return JsonReader.Token.STRING;
            case 12:
            case 13:
            case 14:
            case 15:
                return JsonReader.Token.NAME;
            case 16:
            case 17:
                return JsonReader.Token.NUMBER;
            case 18:
                return JsonReader.Token.END_DOCUMENT;
            default:
                throw new AssertionError();
        }
    }

    private int doPeek() throws IOException {
        int peekStack = this.scopes[this.stackSize - 1];
        if (peekStack == 1) {
            this.scopes[this.stackSize - 1] = 2;
        } else if (peekStack == 2) {
            int c = nextNonWhitespace(true);
            this.buffer.readByte();
            switch (c) {
                case 44:
                    break;
                case 59:
                    checkLenient();
                    break;
                case 93:
                    this.peeked = 4;
                    return 4;
                default:
                    throw syntaxError("Unterminated array");
            }
        } else {
            if (peekStack == 3 || peekStack == 5) {
                this.scopes[this.stackSize - 1] = 4;
                if (peekStack == 5) {
                    int c2 = nextNonWhitespace(true);
                    this.buffer.readByte();
                    switch (c2) {
                        case 44:
                            break;
                        case 59:
                            checkLenient();
                            break;
                        case 125:
                            this.peeked = 2;
                            return 2;
                        default:
                            throw syntaxError("Unterminated object");
                    }
                }
                int c3 = nextNonWhitespace(true);
                switch (c3) {
                    case 34:
                        this.buffer.readByte();
                        this.peeked = 13;
                        return 13;
                    case 39:
                        this.buffer.readByte();
                        checkLenient();
                        this.peeked = 12;
                        return 12;
                    case 125:
                        if (peekStack != 5) {
                            this.buffer.readByte();
                            this.peeked = 2;
                            return 2;
                        }
                        throw syntaxError("Expected name");
                    default:
                        checkLenient();
                        if (isLiteral((char) c3)) {
                            this.peeked = 14;
                            return 14;
                        }
                        throw syntaxError("Expected name");
                }
            }
            if (peekStack == 4) {
                this.scopes[this.stackSize - 1] = 5;
                int c4 = nextNonWhitespace(true);
                this.buffer.readByte();
                switch (c4) {
                    case 58:
                        break;
                    case 59:
                    case 60:
                    default:
                        throw syntaxError("Expected ':'");
                    case 61:
                        checkLenient();
                        if (this.source.request(1L) && this.buffer.getByte(0L) == 62) {
                            this.buffer.readByte();
                            break;
                        }
                        break;
                }
            } else if (peekStack == 6) {
                this.scopes[this.stackSize - 1] = 7;
            } else if (peekStack == 7) {
                if (nextNonWhitespace(false) == -1) {
                    this.peeked = 18;
                    return 18;
                }
                checkLenient();
            } else if (peekStack == 8) {
                throw new IllegalStateException("JsonReader is closed");
            }
        }
        switch (nextNonWhitespace(true)) {
            case 34:
                this.buffer.readByte();
                this.peeked = 9;
                return 9;
            case 39:
                checkLenient();
                this.buffer.readByte();
                this.peeked = 8;
                return 8;
            case 44:
            case 59:
                break;
            case 91:
                this.buffer.readByte();
                this.peeked = 3;
                return 3;
            case 93:
                if (peekStack == 1) {
                    this.buffer.readByte();
                    this.peeked = 4;
                    return 4;
                }
                break;
            case 123:
                this.buffer.readByte();
                this.peeked = 1;
                return 1;
            default:
                int result = peekKeyword();
                if (result == 0) {
                    int result2 = peekNumber();
                    if (result2 == 0) {
                        if (!isLiteral(this.buffer.getByte(0L))) {
                            throw syntaxError("Expected value");
                        }
                        checkLenient();
                        this.peeked = 10;
                        return 10;
                    }
                    return result2;
                }
                return result;
        }
        if (peekStack == 1 || peekStack == 2) {
            checkLenient();
            this.peeked = 7;
            return 7;
        }
        throw syntaxError("Unexpected value");
    }

    private int peekKeyword() throws IOException {
        String keyword;
        String keywordUpper;
        int peeking;
        byte c = this.buffer.getByte(0L);
        if (c == 116 || c == 84) {
            keyword = "true";
            keywordUpper = "TRUE";
            peeking = 5;
        } else if (c == 102 || c == 70) {
            keyword = "false";
            keywordUpper = "FALSE";
            peeking = 6;
        } else {
            if (c != 110 && c != 78) {
                return 0;
            }
            keyword = "null";
            keywordUpper = "NULL";
            peeking = 7;
        }
        int length = keyword.length();
        for (int i = 1; i < length; i++) {
            if (!this.source.request(i + 1)) {
                return 0;
            }
            byte c2 = this.buffer.getByte(i);
            if (c2 != keyword.charAt(i) && c2 != keywordUpper.charAt(i)) {
                return 0;
            }
        }
        if (this.source.request(length + 1) && isLiteral(this.buffer.getByte(length))) {
            return 0;
        }
        this.buffer.skip(length);
        this.peeked = peeking;
        return peeking;
    }

    private int peekNumber() throws IOException {
        long value = 0;
        boolean negative = false;
        boolean fitsInLong = true;
        int last = 0;
        for (int i = 0; this.source.request(i + 1); i++) {
            byte c = this.buffer.getByte(i);
            switch (c) {
                case 43:
                    if (last == 5) {
                        last = 6;
                        continue;
                    } else {
                        return 0;
                    }
                case 45:
                    if (last == 0) {
                        negative = true;
                        last = 1;
                        continue;
                    } else if (last == 5) {
                        last = 6;
                    } else {
                        return 0;
                    }
                case 46:
                    if (last == 2) {
                        last = 3;
                        continue;
                    } else {
                        return 0;
                    }
                case 69:
                case 101:
                    if (last == 2 || last == 4) {
                        last = 5;
                        continue;
                    } else {
                        return 0;
                    }
                    break;
                default:
                    if (c < 48 || c > 57) {
                        if (isLiteral(c)) {
                            return 0;
                        }
                    } else {
                        if (last == 1 || last == 0) {
                            value = -(c - 48);
                            last = 2;
                        } else if (last == 2) {
                            if (value == 0) {
                                return 0;
                            }
                            long newValue = (10 * value) - (c - 48);
                            fitsInLong &= value > MIN_INCOMPLETE_INTEGER || (value == MIN_INCOMPLETE_INTEGER && newValue < value);
                            value = newValue;
                        } else if (last == 3) {
                            last = 4;
                        } else if (last == 5 || last == 6) {
                            last = 7;
                        }
                    }
                    break;
            }
            if (last != 2 && fitsInLong && ((value != Long.MIN_VALUE || negative) && (value != 0 || !negative))) {
                if (!negative) {
                    value = -value;
                }
                this.peekedLong = value;
                this.buffer.skip(i);
                this.peeked = 16;
                return 16;
            }
            if (last != 2 || last == 4 || last == 7) {
                this.peekedNumberLength = i;
                this.peeked = 17;
                return 17;
            }
            return 0;
        }
        if (last != 2) {
        }
        if (last != 2) {
        }
        this.peekedNumberLength = i;
        this.peeked = 17;
        return 17;
    }

    private boolean isLiteral(int c) throws IOException {
        switch (c) {
            case 35:
            case 47:
            case 59:
            case 61:
            case 92:
                checkLenient();
            case 9:
            case 10:
            case 12:
            case 13:
            case 32:
            case 44:
            case 58:
            case 91:
            case 93:
            case 123:
            case 125:
                return false;
            default:
                return true;
        }
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public String nextName() throws IOException {
        String result;
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 14) {
            result = nextUnquotedValue();
        } else if (p == 13) {
            result = nextQuotedValue(DOUBLE_QUOTE_OR_SLASH);
        } else if (p == 12) {
            result = nextQuotedValue(SINGLE_QUOTE_OR_SLASH);
        } else if (p == 15) {
            result = this.peekedString;
        } else {
            throw new JsonDataException("Expected a name but was " + peek() + " at path " + getPath());
        }
        this.peeked = 0;
        this.pathNames[this.stackSize - 1] = result;
        return result;
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public int selectName(JsonReader.Options options) throws IOException {
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p < 12 || p > 15) {
            return -1;
        }
        if (p == 15) {
            return findName(this.peekedString, options);
        }
        int result = this.source.select(options.doubleQuoteSuffix);
        if (result != -1) {
            this.peeked = 0;
            this.pathNames[this.stackSize - 1] = options.strings[result];
            return result;
        }
        String lastPathName = this.pathNames[this.stackSize - 1];
        String nextName = nextName();
        int result2 = findName(nextName, options);
        if (result2 == -1) {
            this.peeked = 15;
            this.peekedString = nextName;
            this.pathNames[this.stackSize - 1] = lastPathName;
            return result2;
        }
        return result2;
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public void skipName() throws IOException {
        if (this.failOnUnknown) {
            throw new JsonDataException("Cannot skip unexpected " + peek() + " at " + getPath());
        }
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 14) {
            skipUnquotedValue();
        } else if (p == 13) {
            skipQuotedValue(DOUBLE_QUOTE_OR_SLASH);
        } else if (p == 12) {
            skipQuotedValue(SINGLE_QUOTE_OR_SLASH);
        } else if (p != 15) {
            throw new JsonDataException("Expected a name but was " + peek() + " at path " + getPath());
        }
        this.peeked = 0;
        this.pathNames[this.stackSize - 1] = "null";
    }

    private int findName(String name, JsonReader.Options options) {
        int size = options.strings.length;
        for (int i = 0; i < size; i++) {
            if (name.equals(options.strings[i])) {
                this.peeked = 0;
                this.pathNames[this.stackSize - 1] = name;
                return i;
            }
        }
        return -1;
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public String nextString() throws IOException {
        String result;
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 10) {
            result = nextUnquotedValue();
        } else if (p == 9) {
            result = nextQuotedValue(DOUBLE_QUOTE_OR_SLASH);
        } else if (p == 8) {
            result = nextQuotedValue(SINGLE_QUOTE_OR_SLASH);
        } else if (p == 11) {
            result = this.peekedString;
            this.peekedString = null;
        } else if (p == 16) {
            result = Long.toString(this.peekedLong);
        } else if (p == 17) {
            result = this.buffer.readUtf8(this.peekedNumberLength);
        } else {
            throw new JsonDataException("Expected a string but was " + peek() + " at path " + getPath());
        }
        this.peeked = 0;
        int[] iArr = this.pathIndices;
        int i = this.stackSize - 1;
        iArr[i] = iArr[i] + 1;
        return result;
    }

    private int findString(String string, JsonReader.Options options) {
        int size = options.strings.length;
        for (int i = 0; i < size; i++) {
            if (string.equals(options.strings[i])) {
                this.peeked = 0;
                int[] iArr = this.pathIndices;
                int i2 = this.stackSize - 1;
                iArr[i2] = iArr[i2] + 1;
                return i;
            }
        }
        return -1;
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public boolean nextBoolean() throws IOException {
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 5) {
            this.peeked = 0;
            int[] iArr = this.pathIndices;
            int i = this.stackSize - 1;
            iArr[i] = iArr[i] + 1;
            return true;
        }
        if (p == 6) {
            this.peeked = 0;
            int[] iArr2 = this.pathIndices;
            int i2 = this.stackSize - 1;
            iArr2[i2] = iArr2[i2] + 1;
            return false;
        }
        throw new JsonDataException("Expected a boolean but was " + peek() + " at path " + getPath());
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public double nextDouble() throws IOException, NumberFormatException {
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 16) {
            this.peeked = 0;
            int[] iArr = this.pathIndices;
            int i = this.stackSize - 1;
            iArr[i] = iArr[i] + 1;
            return this.peekedLong;
        }
        if (p == 17) {
            this.peekedString = this.buffer.readUtf8(this.peekedNumberLength);
        } else if (p == 9) {
            this.peekedString = nextQuotedValue(DOUBLE_QUOTE_OR_SLASH);
        } else if (p == 8) {
            this.peekedString = nextQuotedValue(SINGLE_QUOTE_OR_SLASH);
        } else if (p == 10) {
            this.peekedString = nextUnquotedValue();
        } else if (p != 11) {
            throw new JsonDataException("Expected a double but was " + peek() + " at path " + getPath());
        }
        this.peeked = 11;
        try {
            double result = Double.parseDouble(this.peekedString);
            if (!this.lenient && (Double.isNaN(result) || Double.isInfinite(result))) {
                throw new JsonEncodingException("JSON forbids NaN and infinities: " + result + " at path " + getPath());
            }
            this.peekedString = null;
            this.peeked = 0;
            int[] iArr2 = this.pathIndices;
            int i2 = this.stackSize - 1;
            iArr2[i2] = iArr2[i2] + 1;
            return result;
        } catch (NumberFormatException e) {
            throw new JsonDataException("Expected a double but was " + this.peekedString + " at path " + getPath());
        }
    }

    private String nextQuotedValue(ByteString runTerminator) throws IOException {
        StringBuilder builder = null;
        while (true) {
            long index = this.source.indexOfElement(runTerminator);
            if (index == -1) {
                throw syntaxError("Unterminated string");
            }
            if (this.buffer.getByte(index) == 92) {
                if (builder == null) {
                    builder = new StringBuilder();
                }
                builder.append(this.buffer.readUtf8(index));
                this.buffer.readByte();
                builder.append(readEscapeCharacter());
            } else {
                if (builder == null) {
                    String result = this.buffer.readUtf8(index);
                    this.buffer.readByte();
                    return result;
                }
                builder.append(this.buffer.readUtf8(index));
                this.buffer.readByte();
                String result2 = builder.toString();
                return result2;
            }
        }
    }

    private String nextUnquotedValue() throws IOException {
        long i = this.source.indexOfElement(UNQUOTED_STRING_TERMINALS);
        return i != -1 ? this.buffer.readUtf8(i) : this.buffer.readUtf8();
    }

    private void skipQuotedValue(ByteString runTerminator) throws IOException {
        while (true) {
            long index = this.source.indexOfElement(runTerminator);
            if (index == -1) {
                throw syntaxError("Unterminated string");
            }
            if (this.buffer.getByte(index) == 92) {
                this.buffer.skip(index + 1);
                readEscapeCharacter();
            } else {
                this.buffer.skip(index + 1);
                return;
            }
        }
    }

    private void skipUnquotedValue() throws IOException {
        long i = this.source.indexOfElement(UNQUOTED_STRING_TERMINALS);
        Buffer buffer = this.buffer;
        if (i == -1) {
            i = this.buffer.size();
        }
        buffer.skip(i);
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public int nextInt() throws IOException, NumberFormatException {
        String strNextQuotedValue;
        int p = this.peeked;
        if (p == 0) {
            p = doPeek();
        }
        if (p == 16) {
            int result = (int) this.peekedLong;
            if (this.peekedLong != result) {
                throw new JsonDataException("Expected an int but was " + this.peekedLong + " at path " + getPath());
            }
            this.peeked = 0;
            int[] iArr = this.pathIndices;
            int i = this.stackSize - 1;
            iArr[i] = iArr[i] + 1;
            return result;
        }
        if (p == 17) {
            this.peekedString = this.buffer.readUtf8(this.peekedNumberLength);
        } else if (p == 9 || p == 8) {
            if (p == 9) {
                strNextQuotedValue = nextQuotedValue(DOUBLE_QUOTE_OR_SLASH);
            } else {
                strNextQuotedValue = nextQuotedValue(SINGLE_QUOTE_OR_SLASH);
            }
            this.peekedString = strNextQuotedValue;
            try {
                int result2 = Integer.parseInt(this.peekedString);
                this.peeked = 0;
                int[] iArr2 = this.pathIndices;
                int i2 = this.stackSize - 1;
                iArr2[i2] = iArr2[i2] + 1;
                return result2;
            } catch (NumberFormatException e) {
            }
        } else if (p != 11) {
            throw new JsonDataException("Expected an int but was " + peek() + " at path " + getPath());
        }
        this.peeked = 11;
        try {
            double asDouble = Double.parseDouble(this.peekedString);
            int result3 = (int) asDouble;
            if (result3 != asDouble) {
                throw new JsonDataException("Expected an int but was " + this.peekedString + " at path " + getPath());
            }
            this.peekedString = null;
            this.peeked = 0;
            int[] iArr3 = this.pathIndices;
            int i3 = this.stackSize - 1;
            iArr3[i3] = iArr3[i3] + 1;
            return result3;
        } catch (NumberFormatException e2) {
            throw new JsonDataException("Expected an int but was " + this.peekedString + " at path " + getPath());
        }
    }

    @Override // java.io.Closeable, java.lang.AutoCloseable
    public void close() throws IOException {
        this.peeked = 0;
        this.scopes[0] = 8;
        this.stackSize = 1;
        this.buffer.clear();
        this.source.close();
    }

    @Override // com.airbnb.lottie.parser.moshi.JsonReader
    public void skipValue() throws IOException {
        if (this.failOnUnknown) {
            throw new JsonDataException("Cannot skip unexpected " + peek() + " at " + getPath());
        }
        int count = 0;
        do {
            int p = this.peeked;
            if (p == 0) {
                p = doPeek();
            }
            if (p == 3) {
                pushScope(1);
                count++;
            } else if (p == 1) {
                pushScope(3);
                count++;
            } else if (p == 4) {
                count--;
                if (count < 0) {
                    throw new JsonDataException("Expected a value but was " + peek() + " at path " + getPath());
                }
                this.stackSize--;
            } else if (p == 2) {
                count--;
                if (count < 0) {
                    throw new JsonDataException("Expected a value but was " + peek() + " at path " + getPath());
                }
                this.stackSize--;
            } else if (p == 14 || p == 10) {
                skipUnquotedValue();
            } else if (p == 9 || p == 13) {
                skipQuotedValue(DOUBLE_QUOTE_OR_SLASH);
            } else if (p == 8 || p == 12) {
                skipQuotedValue(SINGLE_QUOTE_OR_SLASH);
            } else if (p == 17) {
                this.buffer.skip(this.peekedNumberLength);
            } else if (p == 18) {
                throw new JsonDataException("Expected a value but was " + peek() + " at path " + getPath());
            }
            this.peeked = 0;
        } while (count != 0);
        int[] iArr = this.pathIndices;
        int i = this.stackSize - 1;
        iArr[i] = iArr[i] + 1;
        this.pathNames[this.stackSize - 1] = "null";
    }

    private int nextNonWhitespace(boolean throwOnEof) throws IOException {
        int p = 0;
        while (this.source.request(p + 1)) {
            int p2 = p + 1;
            int c = this.buffer.getByte(p);
            if (c == 10 || c == 32 || c == 13) {
                p = p2;
            } else if (c == 9) {
                p = p2;
            } else {
                this.buffer.skip(p2 - 1);
                if (c == 47) {
                    if (this.source.request(2L)) {
                        checkLenient();
                        byte peek = this.buffer.getByte(1L);
                        switch (peek) {
                            case 42:
                                this.buffer.readByte();
                                this.buffer.readByte();
                                if (!skipToEndOfBlockComment()) {
                                    throw syntaxError("Unterminated comment");
                                }
                                p = 0;
                                break;
                            case 47:
                                this.buffer.readByte();
                                this.buffer.readByte();
                                skipToEndOfLine();
                                p = 0;
                                break;
                            default:
                                return c;
                        }
                    } else {
                        return c;
                    }
                } else if (c == 35) {
                    checkLenient();
                    skipToEndOfLine();
                    p = 0;
                } else {
                    return c;
                }
            }
        }
        if (throwOnEof) {
            throw new EOFException("End of input");
        }
        return -1;
    }

    private void checkLenient() throws IOException {
        if (!this.lenient) {
            throw syntaxError("Use JsonReader.setLenient(true) to accept malformed JSON");
        }
    }

    private void skipToEndOfLine() throws IOException {
        long index = this.source.indexOfElement(LINEFEED_OR_CARRIAGE_RETURN);
        this.buffer.skip(index != -1 ? 1 + index : this.buffer.size());
    }

    private boolean skipToEndOfBlockComment() throws IOException {
        long index = this.source.indexOf(CLOSING_BLOCK_COMMENT);
        boolean found = index != -1;
        this.buffer.skip(found ? CLOSING_BLOCK_COMMENT.size() + index : this.buffer.size());
        return found;
    }

    public String toString() {
        return "JsonReader(" + this.source + ")";
    }

    private char readEscapeCharacter() throws IOException {
        int i;
        if (!this.source.request(1L)) {
            throw syntaxError("Unterminated escape sequence");
        }
        byte escaped = this.buffer.readByte();
        switch (escaped) {
            case 10:
            case 34:
            case 39:
            case 47:
            case 92:
                char result = (char) escaped;
                return result;
            case 98:
                return '\b';
            case 102:
                return '\f';
            case 110:
                return '\n';
            case 114:
                return '\r';
            case 116:
                return '\t';
            case 117:
                if (!this.source.request(4L)) {
                    throw new EOFException("Unterminated escape sequence at path " + getPath());
                }
                char result2 = 0;
                int end = 0 + 4;
                for (int i2 = 0; i2 < end; i2++) {
                    byte c = this.buffer.getByte(i2);
                    char result3 = (char) (result2 << 4);
                    if (c >= 48 && c <= 57) {
                        i = c - 48;
                    } else if (c >= 97 && c <= 102) {
                        i = (c - 97) + 10;
                    } else if (c >= 65 && c <= 70) {
                        i = (c - 65) + 10;
                    } else {
                        throw syntaxError("\\u" + this.buffer.readUtf8(4L));
                    }
                    result2 = (char) (i + result3);
                }
                this.buffer.skip(4L);
                return result2;
            default:
                if (!this.lenient) {
                    throw syntaxError("Invalid escape sequence: \\" + ((char) escaped));
                }
                char result4 = (char) escaped;
                return result4;
        }
    }
}
