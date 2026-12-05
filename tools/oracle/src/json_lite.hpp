// Minimal JSON reader for the rate table file. Numbers are kept as their source text so they can be
// converted to fixed-point integers without passing through floating point.
#pragma once

#include <cstddef>
#include <stdexcept>
#include <string>
#include <utility>
#include <vector>

namespace oracle {

struct Json {
    enum class Kind { Null, Boolean, Number, String, Array, Object };

    Kind kind = Kind::Null;
    bool boolean = false;
    std::string text;                 // number text or string value
    std::vector<Json> items;          // array elements, or object values
    std::vector<std::string> keys;    // object keys, parallel to items

    const Json& at(const std::string& key) const {
        if (kind != Kind::Object) throw std::runtime_error("not an object when looking up '" + key + "'");
        for (std::size_t i = 0; i < keys.size(); ++i) {
            if (keys[i] == key) return items[i];
        }
        throw std::runtime_error("missing key '" + key + "'");
    }
};

class JsonReader {
public:
    explicit JsonReader(std::string text) : text_(std::move(text)) {}

    Json parse() {
        skip_whitespace();
        Json value = read_value(0);
        skip_whitespace();
        if (pos_ != text_.size()) fail("trailing content");
        return value;
    }

private:
    std::string text_;
    std::size_t pos_ = 0;

    [[noreturn]] void fail(const std::string& message) const {
        throw std::runtime_error("JSON error at offset " + std::to_string(pos_) + ": " + message);
    }

    char peek() const { return pos_ < text_.size() ? text_[pos_] : '\0'; }

    void skip_whitespace() {
        while (pos_ < text_.size() &&
               (text_[pos_] == ' ' || text_[pos_] == '\t' || text_[pos_] == '\n' || text_[pos_] == '\r')) {
            ++pos_;
        }
    }

    void expect(char c) {
        if (peek() != c) fail(std::string("expected '") + c + "'");
        ++pos_;
    }

    Json read_value(int depth) {
        if (depth > 32) fail("nested too deeply");
        const char c = peek();
        if (c == '{') return read_object(depth);
        if (c == '[') return read_array(depth);
        if (c == '"') {
            Json value;
            value.kind = Json::Kind::String;
            value.text = read_string();
            return value;
        }
        if (c == '-' || (c >= '0' && c <= '9')) return read_number();
        if (text_.compare(pos_, 4, "true") == 0) return literal(4, Json::Kind::Boolean, true);
        if (text_.compare(pos_, 5, "false") == 0) return literal(5, Json::Kind::Boolean, false);
        if (text_.compare(pos_, 4, "null") == 0) return literal(4, Json::Kind::Null, false);
        fail("unexpected character");
    }

    Json literal(std::size_t length, Json::Kind kind, bool flag) {
        pos_ += length;
        Json value;
        value.kind = kind;
        value.boolean = flag;
        return value;
    }

    Json read_object(int depth) {
        Json object;
        object.kind = Json::Kind::Object;
        expect('{');
        skip_whitespace();
        if (peek() == '}') {
            ++pos_;
            return object;
        }
        for (;;) {
            skip_whitespace();
            if (peek() != '"') fail("expected a key");
            std::string key = read_string();
            for (const auto& existing : object.keys) {
                if (existing == key) fail("duplicate key '" + key + "'");
            }
            skip_whitespace();
            expect(':');
            skip_whitespace();
            object.keys.push_back(key);
            object.items.push_back(read_value(depth + 1));
            skip_whitespace();
            if (peek() == ',') {
                ++pos_;
                continue;
            }
            expect('}');
            return object;
        }
    }

    Json read_array(int depth) {
        Json array;
        array.kind = Json::Kind::Array;
        expect('[');
        skip_whitespace();
        if (peek() == ']') {
            ++pos_;
            return array;
        }
        for (;;) {
            skip_whitespace();
            array.items.push_back(read_value(depth + 1));
            skip_whitespace();
            if (peek() == ',') {
                ++pos_;
                continue;
            }
            expect(']');
            return array;
        }
    }

    std::string read_string() {
        expect('"');
        std::string out;
        for (;;) {
            if (pos_ >= text_.size()) fail("unterminated string");
            const char c = text_[pos_++];
            if (c == '"') return out;
            if (static_cast<unsigned char>(c) < 0x20) fail("control character in string");
            if (c != '\\') {
                out.push_back(c);
                continue;
            }
            if (pos_ >= text_.size()) fail("unterminated escape");
            const char e = text_[pos_++];
            switch (e) {
                case '"': out.push_back('"'); break;
                case '\\': out.push_back('\\'); break;
                case '/': out.push_back('/'); break;
                case 'b': out.push_back('\b'); break;
                case 'f': out.push_back('\f'); break;
                case 'n': out.push_back('\n'); break;
                case 'r': out.push_back('\r'); break;
                case 't': out.push_back('\t'); break;
                default: fail("unsupported escape");  // \u escapes do not occur in the rate file
            }
        }
    }

    Json read_number() {
        const std::size_t start = pos_;
        if (peek() == '-') ++pos_;
        if (peek() == '0') {
            ++pos_;
        } else if (peek() >= '1' && peek() <= '9') {
            while (peek() >= '0' && peek() <= '9') ++pos_;
        } else {
            fail("invalid number");
        }
        if (peek() == '.') {
            ++pos_;
            if (!(peek() >= '0' && peek() <= '9')) fail("invalid number");
            while (peek() >= '0' && peek() <= '9') ++pos_;
        }
        if (peek() == 'e' || peek() == 'E') fail("exponent notation is not supported");
        Json value;
        value.kind = Json::Kind::Number;
        value.text = text_.substr(start, pos_ - start);
        return value;
    }
};

}  // namespace oracle
