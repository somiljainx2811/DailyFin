#include <jni.h>
#include "shop.h"
#include "split.h"

static std::vector<jlong> read(JNIEnv* e, jlongArray a) {
    std::vector<jlong> v(e->GetArrayLength(a));
    e->GetLongArrayRegion(a, 0, v.size(), v.data());
    return v;
}
static jlongArray write(JNIEnv* e, const std::vector<jlong>& v) {
    jlongArray a = e->NewLongArray(v.size());
    e->SetLongArrayRegion(a, 0, v.size(), v.data());
    return a;
}
#define FN(name) extern "C" JNIEXPORT jlongArray JNICALL Java_com_somil_dailyfin_Core_##name

// An empty result means invalid input.
FN(split)(JNIEnv* e, jobject, jlong amount, jlongArray weights) {
    std::vector<jlong> out;
    try {
        trip::Weights w;
        auto in = read(e, weights);
        for (size_t i = 0; i < in.size(); ++i) w[i] = in[i];
        for (auto& [p, v] : trip::allocate(amount, w)) out.push_back(v);
    } catch (const std::exception&) { out.clear(); }
    return write(e, out);
}
FN(settle)(JNIEnv* e, jobject, jlongArray balances) {
    trip::Amounts b;
    auto in = read(e, balances);
    for (size_t i = 0; i < in.size(); ++i) b[i] = in[i];
    std::vector<jlong> out;
    for (auto& t : trip::settle(b)) out.insert(out.end(), {t.from, t.to, t.amount});
    return write(e, out);
}
FN(rank)(JNIEnv* e, jobject, jlongArray sizes, jlongArray paise) {
    std::vector<jlong> out;
    try {
        auto s = read(e, sizes), p = read(e, paise);
        shop::ShopGroup g("", shop::Unit::Gram);
        for (size_t i = 0; i < s.size(); ++i) g.add({std::to_string(i), s[i], p[i]}, shop::Unit::Gram);
        for (auto& o : g.ranked()) out.push_back(std::stoll(o.name));
    } catch (const std::exception&) { out.clear(); }
    return write(e, out);
}
