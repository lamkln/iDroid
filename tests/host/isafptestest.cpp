// SPDX-License-Identifier: GPL-3.0-or-later

// Portable FEAT_JSCVT / FEAT_FRINTTS cases for kernel/isa_fp.h. Runs on x86_64
// and arm64 hosts without guest process state (unlike isacompattest).
#include <cmath>
#include <cstdio>
#include <cstdint>
#include <cstring>

#include "../../kernel/isa_fp.h"

using namespace idroid::isa_fp;

namespace {

int g_fails;

void check(bool ok, const char* what) {
  printf("  %-60s %s\n", what, ok ? "ok" : "FAIL");
  if (!ok) ++g_fails;
}

uint64_t dbits(double v) {
  uint64_t u;
  memcpy(&u, &v, 8);
  return u;
}

void test_jscvt() {
  printf("jscvt:\n");
  {
    const auto r = jscvt(dbits(0.0), 0);
    check(r.value == 0 && r.exact && r.exception == 0 && !r.refuse, "exact +0");
  }
  {
    // NZCV.Z clear (inexact conversion); FPSR stays clean — matches FJCVTZS.
    const auto r = jscvt(dbits(-0.0), 0);
    check(r.value == 0 && !r.exact && r.exception == 0 && !r.refuse, "inexact -0 (Z clear, no IXC)");
  }
  {
    const auto r = jscvt(dbits(42.0), 0);
    check(r.value == 42 && r.exact && r.exception == 0, "exact 42");
  }
  {
    const auto r = jscvt(dbits(1.5), 0);
    check(r.value == 1 && !r.exact && r.exception == kInexact, "trunc 1.5 -> 1 IXC");
  }
  {
    const auto r = jscvt(dbits(-1.5), 0);
    check(r.value == static_cast<uint32_t>(-1) && r.exception == kInexact, "trunc -1.5");
  }
  {
    const auto r = jscvt(dbits(NAN), 0);
    check(r.exception == kInvalid && !r.exact, "NaN -> IOC");
  }
  {
    const auto r = jscvt(dbits(INFINITY), 0);
    check(r.exception == kInvalid, "+Inf -> IOC");
  }
  {
    const auto r = jscvt(dbits(0x1p32), 0);
    check(r.exception == kInvalid, "2^32 out of signed 32 -> IOC");
  }
  {
    // Subnormal with FZ: IDC instead of IXC.
    const uint64_t sub = 1ull;  // smallest positive double subnormal
    const auto soft = jscvt(sub, 0);
    const auto hard = jscvt(sub, kFpcrFz);
    check(soft.exception == kInexact && hard.exception == kInputDenormal,
          "subnormal: IXC without FZ, IDC with FZ");
  }
  {
    const auto r = jscvt(dbits(1.0), kFpcrAhFiz);
    check(r.refuse, "AH/FIZ refuse");
  }
  {
    const auto r = jscvt(dbits(1.5), kInexact << 8);
    check(r.refuse && r.exception == kInexact, "trapping IXC refuse");
  }
}

void test_frintts() {
  printf("frintts:\n");
  {
    const auto r = frintts(1.5, 0, /*toward_zero=*/true, /*wide=*/false);
    check(r.value == 1.0 && (r.exception & kInexact) && !r.refuse, "frint32z 1.5 -> 1");
  }
  {
    const auto r = frintts(-1.5, 0, true, false);
    check(r.value == -1.0 && (r.exception & kInexact), "frint32z -1.5 -> -1");
  }
  {
    const auto r = frintts(1.5, 0, /*toward_zero=*/false, false);  // RMode=RN
    check(r.value == 2.0 && (r.exception & kInexact), "frint32x RN 1.5 -> 2");
  }
  {
    const auto r = frintts(NAN, 0, true, false);
    check(r.value == -0x1p31 && (r.exception & kInvalid), "NaN -> most-neg int32 + IOC");
  }
  {
    const auto r = frintts(INFINITY, 0, true, true);
    check(r.value == -0x1p63 && (r.exception & kInvalid), "+Inf wide -> most-neg int64 + IOC");
  }
  {
    const auto r = frintts(0x1p31, 0, true, false);
    check(r.value == -0x1p31 && (r.exception & kInvalid), "2^31 out of int32");
  }
  {
    const double sub = std::ldexp(1.0, -1070);
    const auto soft = frintts(sub, 0, true, false);
    const auto hard = frintts(sub, kFpcrFz, true, false);
    check((soft.exception & kInexact) && soft.value == 0.0, "subnormal without FZ: IXC");
    check((hard.exception & kInputDenormal) && hard.value == 0.0 &&
              !std::signbit(hard.value),
          "subnormal with FZ: IDC and +0");
  }
  {
    const auto r = frintts(-std::ldexp(1.0, -1070), kFpcrFz, true, false);
    check((r.exception & kInputDenormal) && r.value == 0.0 && std::signbit(r.value),
          "negative subnormal with FZ: signed -0");
  }
  {
    const auto r = frintts(1.0, kFpcrAhFiz, true, false);
    check(r.refuse, "AH/FIZ refuse");
  }
  {
    const auto r = frintts(1.5, kInexact << 8, true, false);
    check(r.refuse, "trapping IXC refuse");
  }
}

}  // namespace

int main() {
  test_jscvt();
  test_frintts();
  printf("isafptestest: %s\n", g_fails ? "FAILED" : "all ok");
  return g_fails ? 1 : 0;
}
