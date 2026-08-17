package com.saurabh.dsa_revision;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class ProblemController {

    @Autowired
    private ProblemService problemService;

    // Home page - Due Today dashboard
    @GetMapping("/")
    public String dashboard(Model model) {
        model.addAttribute("dueToday", problemService.getDueToday());
        return "dashboard";
    }

    // All problems page
    @GetMapping("/problems")
    public String allProblems(Model model) {
        model.addAttribute("problems", problemService.getAllProblems());
        return "problems";
    }

    // Show add problem form
    @GetMapping("/problems/add")
    public String showAddForm(Model model) {
        model.addAttribute("problem", new Problem());
        model.addAttribute("difficulties", Difficulty.values());
        return "add-problem";
    }

    // Handle add problem form submission
    @PostMapping("/problems/add")
    public String addProblem(@ModelAttribute Problem problem) {
        problemService.addProblem(problem);
        return "redirect:/problems";
    }

    // Problem detail page
    @GetMapping("/problems/{id}")
    public String problemDetail(@PathVariable Long id, Model model) {
        model.addAttribute("problem", problemService.getProblemById(id));
        return "problem-detail";
    }

    // Handle solved/forgot button
    @PostMapping("/revision/{revisionId}")
    public String processRevision(@PathVariable Long revisionId,
                                  @RequestParam boolean solved) {
        problemService.processRevision(revisionId, solved);
        return "redirect:/";
    }
}