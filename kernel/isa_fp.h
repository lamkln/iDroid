// SPDX-License-Identifier: GPL-3.0-or-later

// Portable FEAT_JSCVT / FEAT_FRINTTS helpers used by kernel/isa_compat.cpp and its host
// tests. No guest process state here, so tests/host/isafptestest.cpp can run on x86_64.
#pragma once
#include <cfenv>
#include <cmath>
#include <cstdint>

namespace idroid::isa_fp {

constexpr uint32_t kInvalid = 1u;
constexpr uint32_t kInexact = 1u << 4;
constexpr uint32_t kInputDenormal = 1u << 7;
constexpr uint32_t kFpcrFz = 1u << 24;  // flush-to-zero
constexpr uint32_t kFpcrAhFiz = 3u;     // alternate FP modes

struct JscvtResult {
  uint32_t value;
  uint32_t exception;  // FPSR sticky bits to OR
  bool exact;          // NZCV.Z
  bool refuse;         // trapping FP exception or unsupported FPCR
};

// FJCVTZS: truncate toward zero modulo 2^32. Z records whether the signed conversion
// was exact; negative zero is inexact.
inline JscvtResult jscvt(uint64_t bits, uint32_t fpcr) {
  JscvtResult r{};
  if (fpcr & kFpcrAhFiz) {
    r.refuse = true;
    return r;
  }
  const unsigned exponent = (bits >> 52) & 0x7ff;
  const uint64_t fraction = bits & ((1ull << 52) - 1);
  const bool negative = bits >> 63;
  r.exact = bits == 0;

  if (exponent == 0x7ff) {
    r.exception = kInvalid;
  } else if (exponent < 1023) {
    if (exponent || fraction)
      r.exception = exponent == 0 && (fpcr & kFpcrFz) ? kInputDenormal : kInexact;
  } else {
    const unsigned shift = exponent - 1023;
    const uint64_t significand = (1ull << 52) | fraction;
    uint64_t magnitude = 0;
    bool integral = true;
    if (shift < 52) {
      const unsigned right = 52 - shift;
      magnitude = significand >> right;
      integral = (significand & ((1ull << right) - 1)) == 0;
    } else if (shift < 84) {
      magnitude = significand << (shift - 52);
    }
    r.value = static_cast<uint32_t>(negative ? 0 - magnitude : magnitude);
    const bool in_range = shift <= 31 && magnitude <= (negative ? 0x80000000ull : 0x7fffffffull);
    r.exception = !in_range ? kInvalid : !integral ? kInexact : 0;
    r.exact = r.exception == 0;
  }
  if (fpcr & (r.exception << 8)) r.refuse = true;
  return r;
}

struct FrintResult {
  double value;
  uint32_t exception;
  bool refuse;
};

// FRINT{32,64}{Z,X}: round to an integral value that fits a 32- or 64-bit integer.
// Toward zero (Z) or as FPCR.RMode says (X). NaN, infinities and out-of-range give the
// most negative integer and Invalid. FPCR.FZ flushes denormal inputs to zero and sets IDC.
inline FrintResult frintts(double v, uint32_t fpcr, bool toward_zero, bool wide) {
  FrintResult r{};
  if (fpcr & kFpcrAhFiz) {
    r.refuse = true;
    return r;
  }
  if ((fpcr & kFpcrFz) && std::fpclassify(v) == FP_SUBNORMAL) {
    v = std::copysign(0.0, v);
    r.exception = kInputDenormal;
  }
  double rounded;
  if (toward_zero) {
    rounded = std::trunc(v);
  } else {
    static constexpr int kModes[] = {FE_TONEAREST, FE_UPWARD, FE_DOWNWARD, FE_TOWARDZERO};
    const int saved = fegetround();
    fesetround(kModes[(fpcr >> 22) & 3]);
    rounded = std::nearbyint(v);
    fesetround(saved);
  }
  const double limit = wide ? 0x1p63 : 0x1p31;
  if (std::isnan(v) || rounded < -limit || rounded >= limit) {
    r.value = -limit;
    r.exception |= kInvalid;
  } else {
    r.value = rounded;
    if (rounded != v) r.exception |= kInexact;
  }
  if (fpcr & (r.exception << 8)) r.refuse = true;
  return r;
}

}  // namespace idroid::isa_fp
