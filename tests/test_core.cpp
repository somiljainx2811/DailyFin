#include <cstdio>
#include <cstdlib>
#include "shop.h"
#include "split.h"

#define CHECK(c) do { if (!(c)) { std::printf("FAIL line %d\n", __LINE__); std::exit(1); } } while (0)
using namespace trip;

int main() {
    const Weights five{{1,1},{2,1},{3,1},{4,1},{5,1}};
    // 5 ate Rs 1000; person 1 paid 700, person 2 paid 300.
    Expense meal{{{1,70000},{2,30000}}, allocate(100000, five)};
    auto b = balances({meal});
    CHECK(b[1] == 50000 && b[2] == 10000 && b[3] == -20000);
    CHECK(settle(b).size() == 4);

    // 4 of 5 bought; 2 paid. Person 5 owes nothing.
    Expense buy{{{3,25000},{4,15000}}, allocate(40000, {{1,1},{2,1},{3,1},{4,1}})};
    CHECK(balances({buy}).count(5) == 0);

    // Rounding never loses a paisa, including refunds.
    CHECK(total(allocate(100, {{1,1},{2,1},{3,1}})) == 100);
    CHECK(total(allocate(-100, {{1,1},{2,1},{3,1}})) == -100);

    // Itemised with 10% extra.
    auto s = itemised({{30000, {{1,1}}}, {10000, {{2,1}}}}, 4000);
    CHECK(s[1] == 33000 && s[2] == 11000);

    // Settling every transfer brings everyone to zero.
    std::vector<Expense> all{meal, buy};
    for (auto& t : settle(balances(all))) all.push_back({{{t.from, t.amount}}, {{t.to, t.amount}}});
    for (auto& [p, v] : balances(all)) CHECK(v == 0);

    shop::ShopGroup chips("Chips", shop::Unit::Gram);
    chips.add({"220 g", 220, 5000}, shop::Unit::Gram);
    chips.add({"300 g", 300, 6500}, shop::Unit::Gram);
    CHECK(chips.ranked().front().name == "300 g");
    std::puts("All tests passed");
}
