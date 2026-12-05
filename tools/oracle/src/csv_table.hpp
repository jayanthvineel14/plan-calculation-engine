// Reader for the golden CSV files: comma separated, first line is the header, no quoting.
#pragma once

#include <fstream>
#include <map>
#include <sstream>
#include <stdexcept>
#include <string>
#include <vector>

namespace oracle {

class CsvRow {
public:
    CsvRow(const std::map<std::string, std::size_t>* columns, std::vector<std::string> values, std::size_t line)
        : columns_(columns), values_(std::move(values)), line_(line) {}

    const std::string& operator[](const std::string& column) const {
        const auto it = columns_->find(column);
        if (it == columns_->end()) throw std::runtime_error("unknown column '" + column + "'");
        return values_[it->second];
    }

    std::size_t line() const { return line_; }

private:
    const std::map<std::string, std::size_t>* columns_;
    std::vector<std::string> values_;
    std::size_t line_;
};

class CsvTable {
public:
    explicit CsvTable(const std::string& path) {
        std::ifstream in(path, std::ios::binary);
        if (!in) throw std::runtime_error("cannot open " + path);
        std::string line;
        std::size_t number = 0;
        std::vector<std::vector<std::string>> raw;
        std::vector<std::size_t> lines;
        while (std::getline(in, line)) {
            ++number;
            if (!line.empty() && line.back() == '\r') line.pop_back();
            if (line.empty()) continue;
            if (line.find('"') != std::string::npos) {
                throw std::runtime_error(path + ":" + std::to_string(number) + ": quoted fields are not supported");
            }
            raw.push_back(split(line));
            lines.push_back(number);
        }
        if (raw.empty()) throw std::runtime_error(path + " is empty");
        for (std::size_t i = 0; i < raw[0].size(); ++i) {
            if (!columns_.emplace(raw[0][i], i).second) {
                throw std::runtime_error(path + ": duplicate column " + raw[0][i]);
            }
        }
        for (std::size_t r = 1; r < raw.size(); ++r) {
            if (raw[r].size() != raw[0].size()) {
                throw std::runtime_error(path + ":" + std::to_string(lines[r]) + ": expected " +
                                         std::to_string(raw[0].size()) + " fields, found " +
                                         std::to_string(raw[r].size()));
            }
            rows_.emplace_back(&columns_, raw[r], lines[r]);
        }
    }

    CsvTable(const CsvTable&) = delete;
    CsvTable& operator=(const CsvTable&) = delete;

    const std::vector<CsvRow>& rows() const { return rows_; }

private:
    std::map<std::string, std::size_t> columns_;
    std::vector<CsvRow> rows_;

    static std::vector<std::string> split(const std::string& line) {
        std::vector<std::string> fields;
        std::string field;
        std::istringstream stream(line);
        while (std::getline(stream, field, ',')) fields.push_back(field);
        if (!line.empty() && line.back() == ',') fields.emplace_back();
        return fields;
    }
};

}  // namespace oracle
