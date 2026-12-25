'use strict';

module.exports = function(target, mode, container) {
    const root = container || document.body;
    let elements;
    if (target?.type === 'div_id') {
        elements = [...root.querySelectorAll('[data-test-id]')]
            .filter(element => element.getAttribute('data-test-id') === target.id);
    } else if (target?.type === 'text') {
        elements = [...root.querySelectorAll('*')].filter(element =>
            element.textContent === target.text &&
            ![...element.children].some(child => child.textContent === target.text));
    } else {
        throw new Error(`Unsupported gesture target: ${JSON.stringify(target)}`);
    }
    if (mode === 'reached') {
        if (elements.length > 1) {
            throw new Error(`Ambiguous scroll destination: ${JSON.stringify(target)}`);
        }
        const element = elements[0];
        if (!element || element.closest('[aria-hidden="true"]')) {
            return false;
        }
        if (getComputedStyle(element).visibility === 'hidden') {
            return false;
        }
        // IntersectionObserver accounts for viewport and ancestor clipping even for pointer-events: none.
        return new Promise(resolve => {
            const observer = new IntersectionObserver(([entry]) => {
                observer.disconnect();
                const rect = entry.boundingClientRect;
                const x = rect.left + rect.width / 2;
                const y = rect.top + rect.height / 2;
                const bounds = container.getBoundingClientRect();
                const visible = entry.intersectionRect;
                resolve(entry.isIntersecting && x >= visible.left && x < visible.right &&
                    y >= visible.top && y < visible.bottom && x >= bounds.left && x < bounds.right &&
                    y >= bounds.top && y < bounds.bottom);
            });
            observer.observe(element);
        });
    }
    if (mode !== 'exists') {
        elements = elements.filter(element => {
            const rect = element.getBoundingClientRect();
            return rect.width > 0 && rect.height > 0 && getComputedStyle(element).visibility !== 'hidden' &&
                !element.closest('[aria-hidden="true"]');
        });
    }
    if (mode === 'text') {
        return elements.length === 1 ? elements[0].innerText : null;
    }
    if (mode === 'nativeSelect') {
        if (elements.length !== 1) {
            return null;
        }
        const [element] = elements;
        return element instanceof HTMLSelectElement ? element : element.querySelector(':scope > select');
    }
    if (mode !== 'get') {
        return elements.length > 0;
    }
    if (elements.length !== 1) {
        throw new Error(`Expected one gesture target, found ${elements.length}: ${JSON.stringify(target)}`);
    }
    return elements[0];
};
