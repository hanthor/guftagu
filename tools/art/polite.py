"""The pictures of the "Listen and point" sets on hello and goodbye, thanks and sorry, and the ways of saying "you" (structured_input.txt).
A bubble shows who is speaking. Most scenes come twice, with one thing changed: who speaks, who is spoken to, or whether somebody is coming or going. draw.py writes them into art.txt with the rest."""
from shapes import *
from packs import body, SIT, stool
from grammar import GROUND, arrow, mango

FLOOR = (TAN, box(0, 68, 120, 12))
OUT = (((-9, -34), (-9, -25)), ((12, -33), (20, -33)))      # one arm held out in front
WAVE = (((-9, -34), (-9, -25)), ((12, -38), (17, -51)))     # one arm raised to wave
JOIN = (((2, -30), (11, -37)), ((8, -30), (12, -37)))       # hands together
WALK = dict(legs=(((-5, -13), (-11, -1)), ((6, -14), (9, 0))))

def grown(x, y=74, s=.92, **k): return body(x, y, s, PLUM, GOLD, TAN, woman=True, **k)
def man(x, y=74, s=.95, **k): return body(x, y, s, NAVY, BROWN, BROWN, **k)
def friend_m(x, y=74, s=.95, **k): return body(x, y, s, CLAY, NAVY, TAN, **k)
def friend_f(x, y=74, s=.92, **k): return body(x, y, s, TEAL, NAVY, BROWN, woman=True, **k)
def boy(x, y=74, s=.62, **k): return body(x, y, s, GOLD, NAVY, BROWN, **{'head': 1.35, **k})
def girl(x, y=74, s=.62, **k): return body(x, y, s, CLAY, TEAL, TAN, woman=True, **{'head': 1.35, **k})
def old_man(x, y=74, s=.9, stick=True, flip=False, **k):
    """White hair and beard, a bent back and a stick."""
    m = -1 if flip else 1; a = math.radians(12); hx, hy = k.get('hip', (0, -26)); fx, fy = hx + 28*math.sin(a), hy - 28*math.cos(a)
    beard = move([(WHITE, f'M{n(fx-3)},{n(fy+2)}Q{n(fx+2)},{n(fy+5)} {n(fx+7)},{n(fy+1)}Q{n(fx+7)},{n(fy+14)} {n(fx+2)},{n(fy+14)}Q{n(fx-3)},{n(fy+11)} {n(fx-3)},{n(fy+2)}Z')], x, y, s, 0, flip)
    arms = {} if 'arms' in k else {'arms': (((-4, -32), (-4, -23)), ((10, -31), (16, -26)))}
    return ([(BROWN, 2.6, f'M{n(x+m*16*s)},{n(y-29*s)}V{y}')] if stick else []) + body(x, y, s, WHITE, GREY, BROWN, hair='F4F6F6', lean=12, flip=flip, **{**arms, **k}) + beard
def old_woman(x, y=74, s=.86, flip=False, **k):
    """White hair under a shawl, and a bent back."""
    a = math.radians(12); hx, hy = k.get('hip', (0, -26)); fx, fy = hx + 28*math.sin(a), hy - 28*math.cos(a)
    shawl = move([(ROSE, f'M{n(fx+3)},{n(fy-9)}Q{n(fx-10)},{n(fy-11)} {n(fx-10)},{n(fy+4)}L{n(hx-9)},{n(hy+2)}L{n(hx-1)},{n(hy-2)}L{n(fx-4)},{n(fy+6)}Q{n(fx-5)},{n(fy-3)} {n(fx+3)},{n(fy-9)}Z')], x, y, s, 0, flip)
    return body(x, y, s, WHITE, ROSE, TAN, hair='F4F6F6', lean=12, woman=True, flip=flip, **k) + shawl
def says(x, y=3, left=True, w=27, h=14): return [(WHITE, bubble(x, y, w, h, left)), (NAVY, circ(x+w*.25, y+h/2, 1.7)+circ(x+w*.5, y+h/2, 1.7)+circ(x+w*.75, y+h/2, 1.7))]
def door(x, w=34): return [(BROWN, box(x, 8, w, 60, 1)), (CREAM, box(x+4, 12, w-8, 56))]
def cup(x, y): return [(WHITE, f'M{x-5},{y-5}h10l-1.500,9h-7Z'), (BROWN, box(x-4.5, y-4.5, 9, 2)), (WHITE, 1.5, f'M{x+5},{y-3}q4,0 3,3t-4,2')]
def water(x, y): return [(WHITE, poly((x-5, y-8), (x+5, y-8), (x+4, y+6), (x-4, y+6))), ('5FA0B8', poly((x-4.4, y-4), (x+4.4, y-4), (x+3.6, y+5), (x-3.6, y+5)))]

def add(pic):
    # ---- Coming or going. The one who comes faces the other; the one who goes has turned away.
    for who, one, back in (('dadi', lambda **k: old_woman(96, flip=True, **k), SKY), ('friend', lambda **k: friend_m(96, flip=True, **k), MINT)):
        kid = who == 'dadi'; child = (lambda x, **k: boy(x, s=.72, **k)) if kid else man
        pic(f'pl_in_{who}', back, GROUND, *one(), *child(38, arms=JOIN if kid else WAVE, **WALK), *arrow(54, 78, 74, NAVY), *says(26 if kid else 40, 9 if kid else 2))
        pic(f'pl_out_{who}', back, GROUND, *one(arms=WAVE), *child(34, flip=True, arms=(((-12, -36), (-18, -47)), ((9, -34), (12, -25))), **WALK), *[q for q in move(arrow(0, 24, 0, NAVY), 26, 74, 1, 0, True)], *says(14 if kid else 2, 9 if kid else 2, False))
    home = lambda: [(CREAM, box(0, 0, 58, 68)), FLOOR, (BROWN, box(56, 4, 5, 64))]
    pic('pl_guest_in', SKY, *home(), *grown(32, arms=OUT), *friend_f(94, flip=True, arms=JOIN, **WALK), *move(arrow(0, 24, 0, NAVY), 92, 74, 1, 0, True), *says(4, 2, False))
    pic('pl_guest_out', SKY, *home(), *grown(32, arms=WAVE), *friend_f(88, **WALK), *arrow(92, 116, 74, NAVY), *says(2, 2, False, 22))
    pic('pl_night', NAVY, (GOLD, circ(100, 15, 9)), (NAVY, circ(104, 12, 8)), (CREAM, star(80, 12, 3)+star(112, 32, 2.5)+star(86, 28, 2)), (BROWN, box(44, 58, 72, 9, 2)+box(110, 42, 6, 34)+box(46, 58, 5, 18)), (WHITE, box(92, 48, 18, 10, 4)),
        (DARK, circ(98, 45, 7.5)), (TAN, circ(97, 46, 6.3)), (DARK, 1.2, 'M92,46h3M98,46h3'), (TEAL, box(46, 50, 46, 12, 5)), *grown(24, 76, .95, arms=OUT), *says(32, 4))
    pic('pl_phone', GOLD, GROUND, *man(56, 76, 1.08, arms=(((-9, -34), (-9, -25)), ((15, -38), (10, -49)))), (DARK, box(64, 19, 5, 13, 1.5)), (CLAY, 2, 'M76,20q5,6 0,12M82,16q8,10 0,20'), *says(20, 2, False))

    # ---- The same moment with either of the two speaking.
    def both(name, back, shapes, a, b):
        """[a] and [b]: the ending of each one's name, and the bubble."""
        for end, talk in (a, b): pic(f'pl_{name}_{end}', back, *shapes, *talk)
    both('water', MINT, [GROUND, *girl(36, s=.78, arms=OUT), *water(56, 45), *old_man(92, flip=True, stick=False, arms=OUT)], ('give', says(24, 4)), ('thank', says(66, 2, False)))
    fallen = [(ORANGE, circ(56, 72, 3.6)+circ(68, 75, 3.6)+circ(77, 70, 3.6)), (TAN, 'M62,60l12,-3l3,10l-12,3Z')]
    both('bump', SKY, [GROUND, *man(42, lean=14, arms=(((-6, -31), (-12, -26)), ((12, -34), (19, -38))), **WALK), *friend_f(86, flip=True, lean=-10, arms=(((-12, -36), (-18, -42)), ((12, -36), (17, -44)))), *fallen, (CLAY, 2.2, 'M64,22v-7M58,25l-5,-5M70,25l5,-5')], ('sorry', says(20, 2, False)), ('fine', says(82, 2)))
    shards = [(WHITE, poly((52, 76), (55, 68), (60, 75))+poly((62, 77), (66, 71), (70, 77))+poly((44, 77), (47, 73), (50, 78))), (BROWN, circ(58, 78, 13, 1.6))]
    both('cup', CREAM, [FLOOR, *boy(34, s=.8, arms=(((-12, -28), (-19, -35)), ((12, -28), (19, -35)))), *shards, *old_woman(92, flip=True, arms=OUT)], ('sorry', says(22, 4)), ('fine', says(66, 2, False)))
    wall = [(CLAY, box(52, 0, 68, 68)), (CREAM, box(62, 8, 48, 60)), FLOOR]
    both('pass', SAND, [*wall, *friend_m(76, 73), *friend_f(97, 73, flip=True), *man(28, 76, arms=OUT)], ('ask', says(14, 2)), ('yes', says(80, 2, False)))

    # ---- "How are you?" from the same woman, to different people.
    asks = lambda: [GROUND, *grown(28, arms=OUT), *says(14, 2)]
    pic('pl_you_old_man', SAND, *asks(), *old_man(90, flip=True))
    pic('pl_you_old_woman', SAND, *asks(), *old_woman(90, flip=True))
    pic('pl_you_friend_m', SKY, *asks(), *friend_m(88, flip=True))
    pic('pl_you_friend_f', SKY, *asks(), *friend_f(88, flip=True))
    pic('pl_you_boy', MINT, *asks(), *boy(84, flip=True))
    pic('pl_you_girl', MINT, *asks(), *girl(84, flip=True))
    pic('pl_you_old_pair', SAND, *asks(), *old_woman(100, 72, flip=True), *old_man(76, 76, flip=True))
    pic('pl_you_friend_pair', SKY, *asks(), *friend_f(100, 72, flip=True), *friend_m(76, 76, flip=True))

    # ---- The same offer to somebody older, and to a friend or a child.
    offer = lambda *held: [*grown(30, arms=OUT), *held, *says(14, 2)]
    table = [(BROWN, box(60, 54, 24, 4, 1)+box(70, 58, 4, 18))]
    sat = lambda one, x=100, **k: [*stool(x, 75, 16), *one(x, 75, flip=True, **{**SIT, **k})]
    pic('pl_tea_old', CREAM, FLOOR, *sat(old_man, stick=False), *table, *offer(*cup(54, 42)))
    pic('pl_tea_friend', CREAM, FLOOR, *sat(friend_m), *table, *offer(*cup(54, 42)))
    for who, one in (('old', lambda: old_man(97, flip=True)), ('friend', lambda: friend_f(97, flip=True))):
        pic(f'pl_door_{who}', SKY, *home(), *grown(36, arms=OUT), *one(), *says(10, 2))
    seat = [(BROWN, box(56, 58, 26, 4, 1)+box(58, 62, 3, 14)+box(77, 62, 3, 14)), (CLAY, 2.6, 'M69,40V51'), (CLAY, poly((64.5, 49), (73.5, 49), (69, 56)))]
    pic('pl_seat_old', MINT, GROUND, *offer(), *seat, *old_woman(102, flip=True))
    pic('pl_seat_girl', MINT, GROUND, *offer(), *seat, *girl(100, flip=True))
    pic('pl_mango_old', CREAM, GROUND, *offer(*mango(56, 41)), *old_woman(92, flip=True, arms=OUT))
    pic('pl_mango_boy', CREAM, GROUND, *offer(*mango(56, 41)), *boy(88, flip=True, arms=(((-9, -34), (-9, -25)), ((12, -36), (19, -42)))))
