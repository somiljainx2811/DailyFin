// Trip expense splitting. All money is integer paise.
#pragma once
#include <algorithm>
#include <cstdint>
#include <cstdlib>
#include <map>
#include <stdexcept>
#include <vector>

namespace trip {

using Paise = std::int64_t;
using Person = int;
using Amounts = std::map<Person, Paise>;
using Weights = std::map<Person, std::int64_t>;
constexpr std::int64_t kLimit = 1000000000;  // Rs 1 crore; keeps products inside int64

inline Paise total(const Amounts& a) {
    Paise t = 0;
    for (auto& [p, v] : a) t += v;
    return t;
}

// Split `amount` by weight so the parts add up exactly (largest remainder).
// Equal split = every weight 1. Negative amounts are refunds.
inline Amounts allocate(Paise amount, const Weights& weights) {
    std::int64_t sum = 0;
    for (auto& [p, w] : weights) {
        if (w < 0 || w > kLimit) throw std::invalid_argument("bad weight");
        sum += w;
    }
    if (sum <= 0 || sum > kLimit || std::llabs(amount) > kLimit)
        throw std::invalid_argument("bad split");
    const Paise abs = std::llabs(amount), sign = amount < 0 ? -1 : 1;
    Amounts out;
    std::vector<std::pair<std::int64_t, Person>> rest;
    Paise used = 0;
    for (auto& [p, w] : weights) {
        out[p] = abs * w / sum;
        used += out[p];
        rest.push_back({-(abs * w % sum), p});
    }
    std::sort(rest.begin(), rest.end());
    for (Paise i = 0; i < abs - used; ++i) out[rest[i].second] += 1;
    for (auto& [p, v] : out) v *= sign;
    return out;
}

struct Expense {
    Amounts paid;   // who handed over money
    Amounts share;  // who consumed; people not involved are left out
};

struct Item {
    Paise price;
    Weights eaters;
};

// Itemised bill. `extra` = tax + tip - discount, spread in proportion to what each person had.
inline Amounts itemised(const std::vector<Item>& items, Paise extra) {
    Amounts share;
    for (auto& item : items)
        for (auto& [p, v] : allocate(item.price, item.eaters)) share[p] += v;
    if (extra != 0)
        for (auto& [p, v] : allocate(extra, Weights(share.begin(), share.end()))) share[p] += v;
    return share;
}

// Positive = should receive, negative = owes.
inline Amounts balances(const std::vector<Expense>& expenses) {
    Amounts bal;
    for (auto& e : expenses) {
        if (total(e.paid) != total(e.share)) throw std::invalid_argument("paid != shared");
        for (auto& [p, v] : e.paid) bal[p] += v;
        for (auto& [p, v] : e.share) bal[p] -= v;
    }
    return bal;
}

struct Transfer { Person from, to; Paise amount; };

// Greedy settle-up: largest debtor pays largest creditor; at most n-1 transfers.
// A repayment is recorded as Expense{{{from, x}}, {{to, x}}}.
inline std::vector<Transfer> settle(Amounts bal) {
    std::vector<Transfer> out;
    while (!bal.empty()) {
        auto less = [](auto& a, auto& b) { return a.second < b.second; };
        auto lo = std::min_element(bal.begin(), bal.end(), less);
        auto hi = std::max_element(bal.begin(), bal.end(), less);
        if (lo->second >= 0 || hi->second <= 0) break;
        const Paise x = std::min(-lo->second, hi->second);
        out.push_back({lo->first, hi->first, x});
        lo->second += x;
        hi->second -= x;
    }
    return out;
}

}  // namespace trip
