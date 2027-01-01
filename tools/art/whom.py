"""The pictures of the "Listen and point" sets on who does it, to whom, for whom and whose it is (structured_input.txt).
In most of them three people stand in the same places. The boy in yellow, with the speech bubble, says the sentence to the one beside him on the mat, and somebody else stands further off. So "I", "you", "he" and "we" can be seen, and only who it is about changes. draw.py writes them into art.txt with the rest."""
from shapes import *
from packs import body, SIT, stool
from grammar import GROUND, WATER, mango, book, umbrella

DOWN = (((-9, -34), (-9, -25)), ((9, -34), (9, -25)))
LOOKS = dict(gold=(GOLD, NAVY, BROWN), teal=(TEAL, NAVY, TAN), plum=(PLUM, NAVY, BROWN), girl=(CLAY, TEAL, TAN), man=(NAVY, BROWN, BROWN), woman=(PLUM, GOLD, TAN))

def someone(who, x, y=74, s=.86, look=1, **k):
    """One of the people, with eyes turned to the right, or to the left if [look] is -1."""
    top, legs, skin = LOOKS[who]; grown = who in ('man', 'woman'); head = 1.15 if grown else 1.35; s = s * (1.12 if grown else 1)
    hx, hy = k.get('hip', (0, -26)); fx, fy = x + hx*s, y + (hy - 28 - 3*(head-1))*s
    eyes = [(DARK, circ(fx + look*3.2*s - 2.8*s, fy + 2.4*s, 1.3*s) + circ(fx + look*3.2*s + 2.8*s, fy + 2.4*s, 1.3*s))]
    if who == 'man': eyes.append((DARK, 2*s, f'M{n(fx+look*2.6*s-3*s)},{n(fy+5.4*s)}h{n(6*s)}'))
    k = {'head': head, 'woman': who in ('girl', 'woman'), 'arms': DOWN, **k}
    if k['woman'] and look == -1: # Mirrored, so that the hair is behind her. The arms and legs stay where they were asked for.
        for part in ('arms', 'legs'):
            if part in k: k[part] = tuple(tuple((-a, b) for a, b in limb) for limb in reversed(k[part]))
        k['flip'] = True
    return body(x, y, s, top, legs, skin, **k) + eyes

def says(x):
    "What the speaker says, above and to the left of a head at [x]."
    return [(WHITE, box(1, 1, 21, 10, 5)+poly((x-7, 10), (x-1, 10), (x-2, 17))), (NAVY, circ(6.5, 6, 1.4)+circ(11.5, 6, 1.4)+circ(16.5, 6, 1.4))]
def mat(x, w): return (GOLD, box(x, 71, w, 6, 3))
def to(x1, y1, x2, y2, up, c=CLAY):
    """A curved arrow over people's heads, coming down on x2,y2."""
    return [(c, 2.4, f'M{n(x1)},{n(y1)}C{n(x1)},{n(up)} {n(x2)},{n(up)} {n(x2)},{n(y2-3)}'), (c, poly((x2-4.2, y2-5), (x2+4.2, y2-5), (x2, y2+1)))]
def cup(x, y): return [(WHITE, 'M%s,%sh11l-1.500,10h-8Z' % (n(x-5.5), n(y-5))), (BROWN, box(x-4.6, y-4, 9.2, 3)), (GREY, 1.4, f'M{n(x+5)},{n(y-3)}q4,1 -.5,5')]

ME, YOU, HIM = 20, 50, 80   # where the three stand
WHOM = dict(me=(ME,), you=(YOU,), him=(HIM,), us=(ME, YOU))

def add(pic, P):
    def three(beside='girl', **k):
        """The boy who speaks, the one he speaks to and the other one. [k] says how each of them stands."""
        return [mat(5, 60), *someone('gold', ME, **k.get('me', {})), *someone(beside, YOU, look=-1, **k.get('you', {})), *someone('plum', HIM, **k.get('him', {})), *says(ME)]

    # ---- I, you, we, they. Those two over there are "they".
    DANCE = dict(arms=(((-13, -42), (-15, -55)), ((13, -42), (15, -55))), legs=(((-3, -13), (-4, 0)), ((10, -17), (17, -6))))
    note = lambda x, y: [(NAVY, circ(x, y, 2.4, 1.9)), (NAVY, 1.5, f'M{n(x+1.8)},{y}v-9q3,1 4,4')]
    for what, pose, back in (('sit', SIT, MINT), ('dance', DANCE, ROSE)):
        for name, busy in (('me', 'a'), ('you', 'b'), ('us', 'ab'), ('them', 'cd')):
            line = [('a', 'gold', 15, 1), ('b', 'girl', 43, -1), ('c', 'plum', 76, 1), ('d', 'teal', 101, -1)]
            pic(f'wh_{what}_{name}', back, GROUND, mat(2, 60),
                *[q for k, who, x, look in line for q in ([*(stool(x, 74, 14) if what == 'sit' and k in busy else []), *someone(who, x, 74, .8, look, **(pose if k in busy else {})), *(note(x+(13 if k in 'bd' else 12), 17) if what == 'dance' and k in busy else [])])], *says(15))

    # ---- The one it is done to. Each pair both ways round.
    for one, other, name in (('gold', 'girl', 'boy_girl'), ('girl', 'gold', 'girl_boy')):
        pic(f'wh_call_{name}', SKY, GROUND, *someone(one, 28, 74, 1, arms=(((-9, -34), (-9, -25)), ((13, -38), (10, -50)))), (CLAY, 2.4, 'M46,18q4,5 0,10M52,14q7,9 0,18M58,10q10,13 0,26'),
            *someone(other, 94, 74, 1, legs=(((-5, -13), (-11, -1)), ((6, -14), (9, 0))), arms=(((-9, -32), (-12, -23)), ((8, -32), (13, -25)))))
        pic(f'wh_feed_{name}', CREAM, GROUND, *stool(82, 74, 17), *someone(one, 34, 74, 1, arms=(((6, -34), (12, -30)), ((14, -38), (25, -44)))), *move(someone(other, 0, 0, 1, 1, **SIT, arms=(((5, -26), (10, -20)), ((4, -26), (11, -19)))), 82, 74, 1, 0, True),
            (GREY, 2.4, 'M58,31L70,34'), (WHITE, circ(71, 34, 3.4, 2.4)), (WHITE, 'M39,42h16q-1,10 -8,10t-8,-10Z'), (GOLD, circ(47, 42, 7, 2.2)))
    for one, other, name in (('man', 'gold', 'man_boy'), ('gold', 'man', 'boy_man')):
        pic(f'wh_lift_{name}', SKY, GROUND, *move(someone(other, 0, 0, .72, arms=(((-8, -34), (-7, -25)), ((8, -34), (7, -25)))), 80, 14 if one == 'man' else 17, 1, -90),
            *someone(one, 60, 77, .78, arms=(((-12, -42), (-11, -62)), ((12, -42), (11, -62)))))
        pic(f'wh_bathe_{name}', MINT, (TEAL, box(0, 68, 120, 12)), *someone(one, 28, 76, .95, arms=(((12, -36), (24, -46)), ((13, -40), (29, -50)))), *move([(CLAY, 'M-8,-6H8L6,7H-6Z'), (WATER, circ(0, -6, 8, 2.2))], 62, 24, 1, 100),
            *someone(other, 86, 86, .85, -1, legs=(((-3, -22), (-4, -17)), ((3, -22), (4, -17))), arms=(((-12, -38), (-7, -47)), ((12, -38), (7, -47)))), (WATER, 3, 'M69,23Q84,20 86,31M68,28Q78,26 79,36M70,19Q92,15 93,34'), (STEEL, 'M60,52H112L106,77H66Z'), (WHITE, circ(66, 52, 5)+circ(76, 50, 5)+circ(98, 50, 6)+circ(107, 52, 4.5)))

    # ---- Me, you, him, us: the dog looks at them, or a mosquito bites them.
    for name, whom in WHOM.items():
        pic(f'wh_dog_{name}', SKY, GROUND, *three(), *move([(c[:6], w, d) for c, w, d in P['dog'][1][1:]], 129, 44, .42, 0, True), *[q for x in whom for q in to(103, 50, x + (6 if x == ME else 0), 20, -4 if x != HIM else 6, NAVY)])
        pic(f'wh_bite_{name}', CREAM, GROUND, *three(), *[q for x in whom for m in [1 if x == HIM else -1] for q in [*move([(c[:6], w, d) for c, w, d in P['mosquito'][1]], x+m*29, 20, .23, 0, m == 1), (CLAY, circ(x+m*7, 32, 2.2))]])

    # ---- The one it is given to.
    for what, thing in (('mango', mango), ('book', book)):
        for one, other, name in (('gold', 'girl', 'boy_girl'), ('girl', 'gold', 'girl_boy')):
            pic(f'wh_give_{what}_{name}', MINT if what == 'mango' else SAND, (GOLD, box(0, 66, 120, 14)), *someone(one, 28, 74, 1, arms=(((-9, -34), (-9, -25)), ((13, -33), (22, -33)))), *someone(other, 92, 74, 1, -1, arms=(((-12, -31), (-19, -28)), ((9, -34), (9, -25)))),
                *move(thing(0, 0), 60, 38, 1.05), *[(CLAY, 3, 'M46,18H70'), (CLAY, poly((68, 12), (77, 18), (68, 24)))])
    for name, whom in WHOM.items():
        poses = {k: {'arms': (((-10, -28), (-4, -31)), ((10, -28), (4, -31)))} for k, x in (('me', ME), ('you', YOU), ('him', HIM)) if x in whom}
        pic(f'wh_tea_{name}', ROSE, GROUND, *three(**poses), *someone('woman', 108, 74, .86, -1, arms=(((-9, -32), (-12, -27)), ((5, -28), (-9, -26)))), (BROWN, box(89, 48, 13, 3, 1)),
            *[q for x in whom for q in [*to(95, 45, x + (6 if x == ME else 0), 20, -4 if x != HIM else 8), *cup(x, 46)]])

    # ---- Whose is it? Both are there each time, and one of them has the lead or the handle.
    for name, x, look, flip in (('left', 20, 1, False), ('right', 100, -1, True)):
        for animal, scale in (('dog', .5), ('cat', .5)):
            who = 'boy' if name == 'left' else 'girl'; m = 1 if name == 'left' else -1
            hand = {'arms': (((-9, -34), (-9, -25)), ((12, -32), (17, -26))) if m == 1 else (((-12, -32), (-17, -26)), ((9, -34), (9, -25)))}
            pic(f'wh_{animal}_{who}', SKY if animal == 'dog' else CREAM, GROUND, *someone('gold', 20, 74, 1, 1, **(hand if m == 1 else {})), *someone('girl', 100, 74, 1, -1, **(hand if m == -1 else {})),
                (CLAY, 1.8, f'M{x+m*17},48Q{x+m*22},62 {60-m*6},58'), *PET[animal](P, 60, 74, m))
        for thing in ('bag', 'umbrella'):
            who = 'man' if name == 'left' else 'woman'; m = 1 if name == 'left' else -1
            reach = ((12, -32), (18, -26)) if thing == 'bag' else ((13, -32), (24, -32)); reach = tuple((m*a, b) for a, b in reach)
            hand = {'arms': (((-9, -34), (-9, -25)), reach) if m == 1 else (reach, ((9, -34), (9, -25)))}; hx = x + m*18
            pic(f'wh_{thing}_{who}', MINT if thing == 'bag' else SAND, GROUND, *someone('man', 22, 74, .95, 1, **(hand if m == 1 else {})), *someone('woman', 98, 74, .95, -1, **(hand if m == -1 else {})),
                *([(BROWN, 2.2, f'M{hx-6},56Q{hx+m*2},36 {hx+10},56'), (ORANGE, box(hx-9, 54, 22, 17, 2)), (CREAM, box(hx-9, 60, 22, 3))] if thing == 'bag' else umbrella(x + m*28, 42)))

    # ---- Mine, yours, his, ours.
    up = lambda side: {'arms': (((-9, -34), (-9, -25)), ((11, -31), (15, -36))) if side == 1 else (((-11, -31), (-15, -36)), ((9, -34), (9, -25)))}
    for name, whom in WHOM.items():
        side = {ME: 1, YOU: -1} if name == 'us' else {ME: -1, YOU: 1, HIM: 1}
        poses = {k: up(side[x]) for k, x in (('me', ME), ('you', YOU), ('him', HIM)) if x in whom}
        tx, ty = dict(me=(7, 23), you=(65, 20), him=(95, 20), us=(35, 20))[name]
        strings = (NAVY, 1.2, ''.join(f'M{n(x+side[x]*13)},43L{tx},{ty+9}' for x in whom))
        pic(f'wh_balloon_{name}', MINT, GROUND, *three(**poses), strings, (CLAY, circ(tx, ty, 6.6, 8)+poly((tx, ty+7), (tx-2.5, ty+11), (tx+2.5, ty+11))), (ROSE, circ(tx-2.5, ty-3, 1.5, 2.2)))
        pic(f'wh_kite_{name}', SKY, GROUND, *three(**poses), strings, (GOLD, poly((tx, ty-9), (tx+6.8, ty-1), (tx, ty+10), (tx-6.8, ty-1))), (CLAY, poly((tx, ty-9), (tx+6.8, ty-1), (tx, ty-1))+poly((tx, ty-1), (tx, ty+10), (tx-6.8, ty-1))))

    # ---- No "I" or "you" in the sentence. All three are boys, so that only the ending tells.
    for what, back in (('eat', CREAM), ('read', MINT)):
        for name, whom in WHOM.items():
            hold = lambda m: {'arms': (((-9, -34), (-9, -25)), ((13, -32), (9, -42))) if m == 1 else (((-13, -32), (-9, -42)), ((9, -34), (9, -25)))} if what == 'eat' else {'arms': (((-11, -28), (-9, -31)), ((11, -28), (9, -31)))}
            side = {ME: -1, YOU: 1, HIM: 1}
            poses = {k: hold(side[x]) for k, x in (('me', ME), ('you', YOU), ('him', HIM)) if x in whom}
            things = [q for x in whom for q in (move(mango(0, 0), x+side[x]*6.5, 36, .5) if what == 'eat' else [(CLAY, poly((x-10, 41), (x, 44), (x+10, 41), (x+10, 53), (x, 56), (x-10, 53))), (WHITE, 1.4, f'M{x},45V55')])]
            pic(f'wh_{what}_{name}', back, GROUND, *three('teal', **poses), *things)

def _dog(P, x, y, m): return move([(c[:6], w, d) for c, w, d in P['dog'][1][1:]], x - m*28, y - 37, .52, 0, m == -1)
def _cat(P, x, y, m):
    c = GREY
    return move([(c, 3.4, 'M-14,-9Q-24,-12 -20,-26'), (c, circ(-3, -11, 13, 8)), (c, 4, 'M-12,-8V-1M-6,-8V-1M3,-8V-1M8,-8V-1'), (c, circ(12, -21, 7.5)), (c, poly((5.5, -23), (6, -32), (12, -27))+poly((12, -27), (18, -32), (18.5, -23))), (DARK, circ(10.5, -22, 1.1)+circ(15.5, -22, 1.1)), (ROSE, circ(13, -19, 1.2)), (CLAY, 2, 'M7,-14.500q5,3 9,0')], x, y, 1, 0, m == -1)
PET = dict(dog=_dog, cat=_cat)
