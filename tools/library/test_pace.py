from pace import measure


def words(n, step, score=.9): return [[i * step, i * step + .2, score, 1, 0] for i in range(n)]


def test_a_long_pause_does_not_make_someone_slow():
    quick = words(5, .3); after = [[w[0] + 9, w[1] + 9, *w[2:]] for w in words(5, .3)]
    assert measure([quick + after])[0] > 2.5 and measure([words(10, .3)])[0] > measure([words(10, .6)])[0]


def test_clear_and_unclear():
    assert measure([words(10, .3, .95)])[1] == 95 and measure([words(10, .3, .5)])[1] == 50


def test_too_little_says_nothing(): assert measure([words(4, .3), None]) is None and measure([]) is None
