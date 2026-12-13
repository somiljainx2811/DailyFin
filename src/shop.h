// Shopping mode: one ShopGroup per product type (chips, biscuits), ranked by unit price.
#pragma once
#include <algorithm>
#include <cstdint>
#include <stdexcept>
#include <string>
#include <vector>

namespace shop {

enum class Unit { Gram, Millilitre, Piece };

struct Option {
    std::string name;
    std::int64_t size;   // total quantity received; "buy 2 get 1" of 220 g = 660
    std::int64_t paise;  // total price paid for it (660 g for 2 x Rs 50 = 10000)
};

class ShopGroup {
public:
    ShopGroup(std::string name, Unit unit) : name_(std::move(name)), unit_(unit) {}

    // Keeps the list ranked as you add, cheapest per unit first.
    void add(const Option& o, Unit unit) {
        if (unit != unit_) throw std::invalid_argument("different unit for this group");
        if (o.size <= 0 || o.size > 1000000000 || o.paise <= 0 || o.paise > 1000000000)
            throw std::invalid_argument("bad size or price");
        auto cheaper = [](const Option& a, const Option& b) { return a.paise * b.size < b.paise * a.size; };
        options_.insert(std::upper_bound(options_.begin(), options_.end(), o, cheaper), o);
    }

    const std::vector<Option>& ranked() const { return options_; }
    const std::string& name() const { return name_; }

    // Price in rupees per 100 g / 100 ml / 100 pieces, for display.
    static double per100(const Option& o) { return static_cast<double>(o.paise) / o.size; }

private:
    std::string name_;
    Unit unit_;
    std::vector<Option> options_;
};

}  // namespace shop
