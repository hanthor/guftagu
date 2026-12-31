"""What the drawings are made of: the colours, and shapes written as paths. A drawing is a list of (colour, path) and (colour, line width, path)."""
import math, re

NAVY, TEAL, GOLD, CLAY, CREAM, ROSE, MINT, SKY, SAND, WHITE, DARK = '1F3A4D', '2F6B5E', 'E9B44C', 'C8553D', 'FBF1DD', 'E3A18F', 'BFD8CF', 'C9DDE6', 'EBD9B4', 'FFFFFF', '14293A'
n = lambda v: f'{v:.1f}'.rstrip('0').rstrip('.')
def circ(x, y, r, ry=None): ry = ry or r; return f'M{n(x-r)},{n(y)}a{n(r)},{n(ry)} 0 1,1 {n(2*r)},0a{n(r)},{n(ry)} 0 1,1 {n(-2*r)},0Z'
def box(x, y, w, h, r=0):
    if not r: return f'M{n(x)},{n(y)}h{n(w)}v{n(h)}h{n(-w)}Z'
    return f'M{n(x+r)},{n(y)}h{n(w-2*r)}a{r},{r} 0 0,1 {r},{r}v{n(h-2*r)}a{r},{r} 0 0,1 {-r},{r}h{n(2*r-w)}a{r},{r} 0 0,1 {-r},{-r}v{n(2*r-h)}a{r},{r} 0 0,1 {r},{-r}Z'
def poly(*p): return 'M' + 'L'.join(f'{n(x)},{n(y)}' for x, y in p) + 'Z'
def arch(x, y, w, h): """A pointed arch standing on y+h."""; return f'M{n(x)},{n(y+h)}V{n(y+h*.45)}Q{n(x)},{n(y+h*.14)} {n(x+w/2)},{n(y)}Q{n(x+w)},{n(y+h*.14)} {n(x+w)},{n(y+h*.45)}V{n(y+h)}Z'
def steam(x, y): return f'M{x},{y}q-4,-4 0,-8t0,-8'
def bubble(x, y, w, h, left=True): return box(x, y, w, h, 7) + (poly((x+8, y+h-2), (x+19, y+h-2), (x+7, y+h+8)) if left else poly((x+w-19, y+h-2), (x+w-8, y+h-2), (x+w-7, y+h+8)))
def star(x, y, r): return 'M' + 'L'.join(f'{n(x+math.sin(k*math.pi/4)*(r if k%2==0 else r*.35))},{n(y-math.cos(k*math.pi/4)*(r if k%2==0 else r*.35))}' for k in range(8)) + 'Z'
BROWN, TAN = '8A5A3C', 'B27B54'
GREY, STEEL, LEAF, ORANGE, PLUM = '8FA1A8', 'DCE4E6', '5E9C76', 'E08A3C', '6B4A6E'

def move(shapes, x=0, y=0, s=1, turn=0, flip=False):
    """The same shapes [s] times as big, turned clockwise by [turn] degrees and mirrored if [flip], with their 0,0 put at x,y. Each path has to use M, L, H, V, Q, T, C, A and Z, large or small."""
    a = math.radians(turn); cos, sin = math.cos(a) * s, math.sin(a) * s; m = -1 if flip else 1
    at = lambda px, py: f'{n(x+px*m*cos-py*sin)},{n(y+px*m*sin+py*cos)}'
    def path(d):
        out, cx, cy, sx, sy, qx, qy = [], 0, 0, 0, 0, 0, 0
        for c, rest in re.findall(r'([MLHVQTCAZ])([^MLHVQTCAZ]*)', d, re.I):
            v = [float(k) for k in re.findall(r'-?(?:\d+\.?\d*|\.\d+)', rest)]; low = c.islower(); C = c.upper()
            if C == 'Z': out.append('Z'); cx, cy = sx, sy; continue
            size = dict(M=2, L=2, H=1, V=1, Q=4, T=2, C=6, A=7)[C]
            for k in range(0, len(v), size):
                w = v[k:k+size]; ox, oy = (cx, cy) if low else (0, 0)
                if C == 'H': p = [(ox + w[0], cy)]
                elif C == 'V': p = [(cx, oy + w[0])]
                elif C == 'A': p = [(ox + w[5], oy + w[6])]
                else: p = [(ox + w[j], oy + w[j+1]) for j in range(0, size, 2)]
                if C == 'T': qx, qy = 2*cx - qx, 2*cy - qy; p = [(qx, qy)] + p
                elif C == 'Q': qx, qy = p[0]
                cx, cy = p[-1]
                if C not in 'QT': qx, qy = cx, cy
                if C == 'M' and k == 0: sx, sy = cx, cy
                if C == 'A': out.append(f'A{n(w[0]*s)},{n(w[1]*s)} {n(w[2]*m+turn)} {int(w[3])},{int(w[4]) if not flip else 1-int(w[4])} {at(*p[0])}')
                else: out.append(('M' if C == 'M' and k == 0 else 'Q' if C in 'QT' else 'C' if C == 'C' else 'L') + ' '.join(at(*q) for q in p))
        return ''.join(out)
    return [(q[0], path(q[1])) if len(q) == 2 else (q[0], q[1]*s, path(q[2])) for q in shapes]
